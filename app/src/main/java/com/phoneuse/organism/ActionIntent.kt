package com.phoneuse.organism

import com.phoneuse.model.*
import kotlinx.serialization.json.*

/** An explicit action must not be vetoed by the text classifier.
 * Ambiguous targets are clarified, never guessed for a sensitive operation. */
object ActionIntent {
    private val action=Regex("""^(?:open|launch|find|search|look up|check|inspect|turn on|turn off|enable|disable|connect|disconnect|start|stop|read|show|write|send|call|dial|set|play|pause|\u043e\u0442\u043a\u0440\u043e\u0439|\u043d\u0430\u0439\u0434\u0438|\u043f\u0440\u043e\u0432\u0435\u0440\u044c|\u0432\u043a\u043b\u044e\u0447\u0438|\u0432\u044b\u043a\u043b\u044e\u0447\u0438)(?:\s+.+)?$""",RegexOption.IGNORE_CASE)
    private val writing=Regex("""^(?:write|draft|compose)\s+(?:an?\s+|the\s+)?(?:essay|poem|story|article|report|letter|code|function)\b""",RegexOption.IGNORE_CASE)
    private val bare=Regex("""^(?:open|launch|find|search|look up|check|inspect|turn on|turn off|enable|disable|connect|disconnect|start|stop|read|show|write|send|call|dial|set|play|pause|\u043e\u0442\u043a\u0440\u043e\u0439|\u043d\u0430\u0439\u0434\u0438|\u043f\u0440\u043e\u0432\u0435\u0440\u044c|\u0432\u043a\u043b\u044e\u0447\u0438|\u0432\u044b\u043a\u043b\u044e\u0447\u0438)$""",RegexOption.IGNORE_CASE)
    fun explicit(text:String):Boolean {
        val s=PhoneCommandPrefix.clean(text).trimEnd('?','!','.').trim()
        return s.length in 1..600 && action.matches(s) && !writing.containsMatchIn(s)
    }
    fun installedTarget(text:String,apps:List<Pair<String,String>>):AppLaunchRequest? {
        findQuery(text)?.let { query ->
            if(LocalPhoneCommand.matchingPackages(query,apps).isNotEmpty())return AppLaunchRequest(query)
        }
        val s=PhoneCommandPrefix.clean(text).trimEnd('?','!','.').trim()
        val m=Regex("""^(turn on|turn off|enable|disable|connect|disconnect)\s+(.+)$""",RegexOption.IGNORE_CASE).matchEntire(s)?:return null
        val name=m.groupValues[2].replace(Regex("""^vpn\s+""",RegexOption.IGNORE_CASE),"")
        val matches=LocalPhoneCommand.matchingPackages(name,apps)
        if(matches.isEmpty())return null
        val vpn=apps.any{it.first in matches && (it.first.contains("vpn",true)||it.second.contains("vpn",true))}
        val follow=if(vpn || m.groupValues[1].lowercase() in setOf("turn off","disable","disconnect"))m.groupValues[1].lowercase(java.util.Locale.ROOT) else ""
        return AppLaunchRequest(name,follow)
    }
    fun missingTarget(text:String)=bare.matches(PhoneCommandPrefix.clean(text).trimEnd('?','!','.').trim())
    fun composeMail(text:String)=Regex("""^(?:write|compose|draft|create)\s+(?:an?\s+)?(?:new\s+)?(?:e[ -]?mail|mail)(?:\s+please)?$""",RegexOption.IGNORE_CASE)
        .matches(PhoneCommandPrefix.clean(text).trimEnd('?','!','.').trim())
    fun findQuery(text:String):String? = Regex("""^(?:find|search(?:\s+for)?|look\s+up|\u043d\u0430\u0439\u0434\u0438|\u043f\u043e\u0438\u0449\u0438)\s+(.+)$""",RegexOption.IGNORE_CASE)
        .matchEntire(PhoneCommandPrefix.clean(text))?.groupValues?.get(1)?.trim()?.takeIf{it.length in 1..380 && it.none(Char::isISOControl)}
    // No implicit external query for personal data, an instruction chain, or a work project.
    fun publicQuery(text:String):String? = findQuery(text)?.takeUnless{
        Regex("""\b(?:my|our|mom|mother|dad|father|contacts?|password|passcode|email|inbox|messages?|files?|clients?|customers?|send|write|open|then|and)\b|\u043c\u043e[\u0439\u044e\u0438\u044f]|\u043c\u0430\u043c|\u043f\u0430\u0440\u043e\u043b|\u043a\u043b\u0438\u0435\u043d\u0442|@|[0-9]{7,}""",RegexOption.IGNORE_CASE).containsMatchIn(it)
    }
}

/** Explicit recipient and literal body; no network, model, or contact guessing required. */
data class EmailDraftRequest(val recipient:String,val body:String,val gmailOnly:Boolean) {
    companion object {
        fun parse(text:String):EmailDraftRequest? {
            val s=PhoneCommandPrefix.clean(text)
            val pattern=Regex("""^(?:(?:open|launch)\s+(?:gmail|email|mail)\s+(?:(?:and|then)\s+)?)?(?:write|wrire|wtrite|draft|compose)\s+(?:(?:an?\s+)?(?:e[ -]?mail|gmail|mail)\s+)?(?:to\s+)?([A-Za-z0-9._+%-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,})(?:\s*:\s*|\s+)(.+)$""",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL))
            val m=pattern.matchEntire(s)?:return null
            val raw=m.groupValues[2].trim()
            val body=if(raw.length>=2 && raw.first()=='"' && raw.last()=='"')raw.substring(1,raw.length-1) else raw
            if(body.isBlank() || body.length>2000 || body.any{it.isISOControl() && it!='\n' && it!='\r' && it!='\t'})return null
            return EmailDraftRequest(m.groupValues[1],body,Regex("""\bgmail\b""",RegexOption.IGNORE_CASE).containsMatchIn(s.substringBefore(m.groupValues[1])))
        }
        private fun encode(s:String)=java.net.URLEncoder.encode(s,"UTF-8").replace("+","%20")
    }
    fun uri(pkg:String):String="intent:${encode(recipient)}?body=${encode(body)}#Intent;scheme=mailto;action=android.intent.action.SENDTO;package=$pkg;end"
}

class EmailComposeClient(private val packages:List<Pair<String,String>>,private val draft:EmailDraftRequest?=null):ModelClient {
    private var turns=0
    private var stage=0
    private var selected:String?=null
    private fun label(p:Pair<String,String>)="${p.second} (${p.first})"
    override suspend fun next(instructions:String,input:List<InputItem>,tools:List<ToolSpec>,onTextDelta:(String)->Unit):ModelTurn {
        fun call(name:String,args:JsonObject):ModelTurn {
            check(tools.any{it.name==name})
            return ModelTurn(null,listOf(InputItem.FunctionCall("compose-${++turns}",name,args.toString())),null)
        }
        fun finish(s:String,ok:Boolean=false,stay:Boolean=false)=call("finish",buildJsonObject{put("summary",s);put("success",ok);put("stay_in_app",stay)})
        fun open(pkg:String):ModelTurn {
            selected=pkg;stage=2
            return call("open_uri",buildJsonObject{put("uri",draft?.uri(pkg) ?: "intent:#Intent;scheme=mailto;action=android.intent.action.SENDTO;package=$pkg;end")})
        }
        val result=input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output.orEmpty()
        if(stage==0){
            if(packages.isEmpty())return finish("No installed email composer found.")
            if(packages.size==1)return open(packages.single().first)
            stage=1
            return call("ask_user",buildJsonObject{put("question","Which mail app?");put("options",JsonArray((packages.take(8).map(::label)+"Cancel").map(::JsonPrimitive)))})
        }
        if(stage==1){
            val p=packages.take(8).singleOrNull{label(it)==result.removePrefix("User answered: ").trim()}
                ?:return finish("Cancelled. No email sent.")
            return open(p.first)
        }
        if(result.startsWith("ERROR")||result.startsWith("STOPPED")||result.startsWith("CANCELLED"))return finish("Could not open email composer.")
        val pkg=result.lineSequence().firstOrNull{it.startsWith("app: ")}?.removePrefix("app: ")?.substringBefore(" |")?.trim()
        if(pkg==selected && result.lineSequence().any{it.contains("editable")})return finish(if(draft==null) "Email editor opened. No email sent." else "Email editor opened with the requested draft. Please review recipient and body; no email sent.",true,true)
        if(turns<6 && tools.any{it.name=="get_screen"}){
            kotlinx.coroutines.delay(750)
            return call("get_screen",buildJsonObject{put("screenshot",false)})
        }
        return finish("Email compose request accepted by Android, but editor not verified. No email sent.",false,pkg==selected)
    }
}
