package com.phoneuse.organism

import com.phoneuse.model.*
import kotlinx.serialization.json.*

/** Open an installed VPN UI. Never silently change network routing or assert a tunnel is connected. */
class VpnLaunchClient(private val requested:String, private val apps:List<Pair<String,String>>):ModelClient {
    private var stage=0
    private var turns=0
    private var selected:Pair<String,String>?=null
    private var choices=emptyList<Pair<String,String>>()
    override suspend fun next(instructions:String,input:List<InputItem>,tools:List<ToolSpec>,onTextDelta:(String)->Unit):ModelTurn {
        fun call(name:String,args:JsonObject):ModelTurn {
            check(tools.any{it.name==name})
            return ModelTurn(null,listOf(InputItem.FunctionCall("vpn-${++turns}",name,args.toString())),null)
        }
        fun finish(s:String,ok:Boolean=false,stay:Boolean=false)=call("finish",buildJsonObject{put("summary",s);put("success",ok);put("stay_in_app",stay)})
        fun open(p:Pair<String,String>):ModelTurn {
            selected=p;stage=2
            return call("open_app",buildJsonObject{put("package",p.first)})
        }
        val result=input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output.orEmpty()
        if(stage==0){
            if(apps.isEmpty())return finish("No installed VPN app was found.")
            val matches=LocalPhoneCommand.matchingPackages(requested,apps)
            if(matches.size==1)return open(apps.first{it.first==matches.single()})
            choices=if(matches.isNotEmpty())apps.filter{it.first in matches}else apps
            if(choices.size>8)return finish("Several VPN apps are available. Name the one you want.")
            stage=1
            return call("ask_user",buildJsonObject{
                put("question",if(matches.isEmpty()) "Requested VPN not found. Open which installed VPN?" else "Which VPN app?")
                put("options",JsonArray((choices.map{label(it)}+"Cancel").map(::JsonPrimitive)))
            })
        }
        if(stage==1){
            val p=choices.singleOrNull{label(it)==result.removePrefix("User answered: ").trim()}
                ?:return finish("Cancelled. Network routing was not changed.")
            return open(p)
        }
        if(result.startsWith("ERROR")||result.startsWith("STOPPED")||result.startsWith("CANCELLED"))
            return finish("VPN app could not be opened.")
        val pkg=result.lineSequence().firstOrNull{it.startsWith("app: ")}?.removePrefix("app: ")?.substringBefore(" |")?.trim()
        if(pkg==selected?.first)return finish("Opened ${selected?.second}. Connect in the app; VPN connection has not been verified.",true,true)
        if(turns<5 && tools.any{it.name=="get_screen"}){
            kotlinx.coroutines.delay(750)
            return call("get_screen",buildJsonObject{put("screenshot",false)})
        }
        return finish("Android accepted the launch request, but the VPN screen could not be verified.",false,false)
    }
    private fun label(p:Pair<String,String>)="${p.second} (${p.first})"
    companion object {
        fun parse(text:String):String? {
            val s=PhoneCommandPrefix.clean(text).trimEnd('.','!','?').trim()
            return Regex("""^(?:open|launch|start|turn\s+on|enable|\u043e\u0442\u043a\u0440\u043e\u0439|\u0432\u043a\u043b\u044e\u0447\u0438)\s+vpn(?:\s+(.{1,80}))?$""",RegexOption.IGNORE_CASE)
                .matchEntire(s)?.groupValues?.get(1)?.trim()
        }
    }
}
