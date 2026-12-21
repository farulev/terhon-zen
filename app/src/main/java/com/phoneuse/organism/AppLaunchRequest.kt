package com.phoneuse.organism

import com.phoneuse.model.*
import kotlinx.serialization.json.*
import java.util.Locale

/** Explicit launch requests bypass semantic classification. The app name is resolved against
 * installed launcher activities, never invented by the model. Follow-up is a separate step. */
data class AppLaunchRequest(val app:String,val followUp:String="") {
    companion object {
        private val verb=Regex("""^(?:(?:find\s+and\s+)?open|launch|\u043e\u0442\u043a\u0440\u043e\u0439|\u0437\u0430\u043f\u0443\u0441\u0442\u0438)\s+(.+)$""",RegexOption.IGNORE_CASE)
        private val split=Regex("""\s*(?:,\s*(?:then\s+)?|\s+(?:and\s+then|and|then|\u0438\s+\u0437\u0430\u0442\u0435\u043c|\u0438|\u0437\u0430\u0442\u0435\u043c)\s+)(?=\S)""",RegexOption.IGNORE_CASE)
        private fun cleanName(s:String)=s.trim().trimEnd('.','!','?').trim()
            .replace(Regex("""^(?:the\s+)?app\s+""",RegexOption.IGNORE_CASE),"")
            .replace(Regex("""\s+(?:app|application)$""",RegexOption.IGNORE_CASE),"").trim()
        private fun key(s:String)=s.lowercase(Locale.ROOT).filter{it.isLetterOrDigit()}
        fun parse(text:String,installed:List<Pair<String,String>>):AppLaunchRequest? {
            val body=verb.matchEntire(PhoneCommandPrefix.clean(text))?.groupValues?.get(1)?.trim() ?:return null
            val whole=cleanName(body)
            if(whole.isBlank())return null
            if(LocalPhoneCommand.matchingPackages(whole,installed).isNotEmpty())return AppLaunchRequest(whole)
            // Voice transcripts often omit "and" between the app and its next action.
            val implicit = Regex("""\s+(?=(?:write|wrire|wtrite|compose|draft|send|message|check|read|find|search|turn\s+on|turn\s+off)\s+)""",RegexOption.IGNORE_CASE)
                .findAll(body).firstOrNull { LocalPhoneCommand.matchingPackages(cleanName(body.substring(0,it.range.first)),installed).isNotEmpty() }
            if(implicit!=null) return AppLaunchRequest(cleanName(body.substring(0,implicit.range.first)),body.substring(implicit.range.last+1).trim().replace(Regex("""^(?:wrire|wtrite)\b""",RegexOption.IGNORE_CASE),"write"))
            val boundary=split.findAll(body).toList().asReversed().firstOrNull{
                val name=cleanName(body.substring(0,it.range.first))
                LocalPhoneCommand.matchingPackages(name,installed).isNotEmpty()
            } ?: split.find(body)
            if(boundary!=null){
                val name=cleanName(body.substring(0,boundary.range.first))
                if(name.isNotBlank())return AppLaunchRequest(name,body.substring(boundary.range.last+1).trim())
            }
            return AppLaunchRequest(whole)
        }
        fun suggestions(name:String,installed:List<Pair<String,String>>):List<Pair<String,String>>{
            val k=key(name)
            if(k.length<3)return emptyList()
            return installed.filter{(_,label)->val l=key(label);l.startsWith(k)||k.startsWith(l)&&l.length>=3}.distinctBy{it.first}.take(8)
        }
    }
}

/** Open first. Never send a compound request into a text-only model or silently claim its completion. */
class AppLaunchClient(
    private val request:AppLaunchRequest,
    private val installed:List<Pair<String,String>>,
    private val continuation: ((String,String)->ModelClient)?=null
):ModelClient {
    private var turns=0
    private var stage=0
    private var reads=0
    private var selected:Pair<String,String>?=null
    private var choices=emptyList<Pair<String,String>>()
    private var delegate:ModelClient?=null
    private fun label(p:Pair<String,String>)="${p.second} (${p.first})"
    override suspend fun next(instructions:String,input:List<InputItem>,tools:List<ToolSpec>,onTextDelta:(String)->Unit):ModelTurn {
        delegate?.let{return it.next(instructions,input,tools,onTextDelta)}
        fun call(name:String,args:JsonObject):ModelTurn {
            check(tools.any{it.name==name})
            return ModelTurn(null,listOf(InputItem.FunctionCall("launch-${++turns}",name,args.toString())),null)
        }
        fun finish(s:String,ok:Boolean=false,stay:Boolean=false)=call("finish",buildJsonObject{put("summary",s);put("success",ok);put("stay_in_app",stay)})
        fun open(p:Pair<String,String>):ModelTurn {
            selected=p;stage=2
            return call("open_app",buildJsonObject{put("package",p.first)})
        }
        val result=input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output.orEmpty()
        if(stage==0){
            val exact=LocalPhoneCommand.matchingPackages(request.app,installed)
            if(exact.size==1)return open(installed.first{it.first==exact.single()})
            choices=if(exact.isNotEmpty())installed.filter{it.first in exact}.take(8) else AppLaunchRequest.suggestions(request.app,installed)
            if(choices.isEmpty())return finish("Installed app not found: ${request.app}. No app was opened.")
            stage=1
            return call("ask_user",buildJsonObject{
                put("question",if(exact.isEmpty())"Exact app not found. Open which installed app?" else "Which app should I open?")
                put("options",JsonArray((choices.map(::label)+"Cancel").map(::JsonPrimitive)))
            })
        }
        if(stage==1){
            val p=choices.singleOrNull{label(it)==result.removePrefix("User answered: ").trim()}
                ?:return finish("App launch cancelled.")
            return open(p)
        }
        if(result.startsWith("ERROR")||result.startsWith("CANCELLED")||result.startsWith("STOPPED"))
            return finish("Android could not open ${selected?.second}.")
        val pkg=result.lineSequence().firstOrNull{it.startsWith("app: ")}?.removePrefix("app: ")?.substringBefore(" |")?.trim()
        if(pkg==selected?.first){
            val p=checkNotNull(selected)
            if(request.followUp.isBlank())return finish("Opened ${p.second}.",true,true)
            if(continuation==null)return finish("Opened ${p.second}. Remaining action not performed: ${request.followUp.take(300)}. The phone planner is unavailable.",false,true)
            delegate=continuation.invoke(p.first,"In ${p.second}, ${request.followUp}")
            return checkNotNull(delegate).next(instructions,input,tools,onTextDelta)
        }
        if(reads++<4 && tools.any{it.name=="get_screen"}){
            kotlinx.coroutines.delay(750)
            return call("get_screen",buildJsonObject{put("screenshot",false)})
        }
        return finish("Android accepted the launch request, but the app screen could not be verified.",false,false)
    }
}
