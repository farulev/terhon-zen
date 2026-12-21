package com.phoneuse.organism

import com.phoneuse.model.*
import kotlinx.serialization.json.*

/** Local, read-only inspection. No model sees inbox contents, no message is opened or changed. */
class EmailInspectClient(private val installed:List<Pair<String,String>>, private val clarify:Boolean=false):ModelClient {
    private var selected:String?=null
    private var stage=0
    private var reads=0
    private var turns=0
    private fun label(p:Pair<String,String>)="${p.second} (${p.first})"
    override suspend fun next(instructions:String,input:List<InputItem>,tools:List<ToolSpec>,onTextDelta:(String)->Unit):ModelTurn {
        fun call(name:String,args:JsonObject):ModelTurn {
            check(tools.any{it.name==name})
            return ModelTurn(null,listOf(InputItem.FunctionCall("email-${++turns}",name,args.toString())),null)
        }
        fun finish(s:String,ok:Boolean=false,stay:Boolean=false)=call("finish",buildJsonObject{put("summary",s);put("success",ok);put("stay_in_app",stay)})
        fun open(p:String):ModelTurn {
            selected=p; stage=2
            return call("open_app",buildJsonObject{put("package",p)})
        }
        val result=input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output.orEmpty()
        if(stage==0 && clarify){
            stage=-1
            return call("ask_user",buildJsonObject{
                put("question","Do you want me to inspect the visible inbox on this phone?")
                put("options",JsonArray(listOf(JsonPrimitive("Inspect email"),JsonPrimitive("Cancel"))))
            })
        }
        if(stage==-1){
            if(result.removePrefix("User answered: ").trim()!="Inspect email")return finish("Email inspection cancelled.")
            stage=0
        }
        if(stage==0){
            if(installed.isEmpty())return finish("No supported email app is installed.")
            if(installed.size==1)return open(installed.single().first)
            stage=1
            return call("ask_user",buildJsonObject{put("question","Which email app should I inspect?");put("options",JsonArray((installed.take(8).map(::label)+"Cancel").map(::JsonPrimitive)))})
        }
        if(stage==1){
            val p=installed.singleOrNull{label(it)==result.removePrefix("User answered: ").trim()}
                ?:return finish("Email inspection cancelled.")
            return open(p.first)
        }
        if(result.startsWith("ERROR")||result.startsWith("CANCELLED")||result.startsWith("STOPPED"))
            return finish("Could not inspect the email app.")
        val pkg=result.lineSequence().firstOrNull{it.startsWith("app: ")}?.removePrefix("app: ")?.substringBefore(" |")?.trim()
        val rows=visibleRows(result,selected)
        if(rows.isNotEmpty())return finish("Visible email screen (not a complete inbox check):\n"+rows.joinToString("\n"){ "- $it" }+"\nNo messages opened, modified or sent.",true,false)
        if(reads++<4 && tools.any{it.name=="get_screen"}){
            kotlinx.coroutines.delay(750)
            return call("get_screen",buildJsonObject{put("screenshot",false)})
        }
        return finish(if(pkg==selected)"Email app is open, but I could not verify an inbox or read its visible entries. Check the screen." else "Email app launch could not be verified.",false,pkg==selected)
    }
    companion object {
        val PACKAGES=setOf("com.google.android.gm","com.microsoft.office.outlook","com.samsung.android.email.provider","com.fsck.k9","net.thunderbird.android","ch.protonmail.android")
        private val inbox=Regex("""\b(?:inbox|primary|unread)\b|входящие|основные|непрочитан|받은편지함|收件箱""",RegexOption.IGNORE_CASE)
        private val noise=Regex("""^(?:inbox|primary|unread|search(?: in mail)?|compose|menu|navigation menu|more options|refresh|mail|gmail|outlook|входящие|основные|поиск|написать|меню)$""",RegexOption.IGNORE_CASE)
        fun visibleRows(screen:String,pkg:String?):List<String> {
            if(pkg==null || pkg !in PACKAGES || !screen.lineSequence().any{it.startsWith("app: $pkg |")})return emptyList()
            if(!screen.lineSequence().filter{it.startsWith("[")}.any{inbox.containsMatchIn(it.substringAfter("\"","").substringBeforeLast("\"",""))})return emptyList()
            return screen.lineSequence().filter{it.startsWith("[") && !it.contains(" password") && !it.contains(" editable")}
                .map{it.substringAfter("\"","").substringBeforeLast("\"","").trim()}
                .filter{it.length>=12 && !noise.matches(it) && !it.contains(Regex("""password|passcode|verification code|one.time code|код подтверждения|пароль""",RegexOption.IGNORE_CASE))}
                .distinct().take(8).toList()
        }
    }
}
