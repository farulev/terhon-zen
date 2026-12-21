package com.phoneuse.organism

import com.phoneuse.model.*
import kotlinx.serialization.json.*

/** Route imperative device requests before any text-only model. Routing is not permission. */
object DeviceIntent {
    private val light = Regex("""^(?:turn\s+(on|off)\s+(?:the\s+)?(?:flashlight|torch|light)(?:\s+on\s+(?:my|the)\s+phone)?|(?:turn\s+(?:the\s+)?(?:flashlight|torch|light)\s+(on|off)))$""",RegexOption.IGNORE_CASE)
    private val russianLight = Regex("""^(\u0432\u043a\u043b\u044e\u0447\u0438|\u0432\u044b\u043a\u043b\u044e\u0447\u0438)\s+\u0444\u043e\u043d\u0430\u0440\u0438\u043a(?:\s+\u043d\u0430\s+\u0442\u0435\u043b\u0435\u0444\u043e\u043d\u0435)?$""",RegexOption.IGNORE_CASE)
    private val action = Regex("""^(?:open|launch|start|turn\s+on|turn\s+off|enable|disable|switch|connect|disconnect|write|message|text|send|call|dial|set|find|search|look\s+up|show|play|pause|stop|increase|decrease|\u043e\u0442\u043a\u0440\u043e\u0439|\u0437\u0430\u043f\u0443\u0441\u0442\u0438|\u0432\u043a\u043b\u044e\u0447\u0438|\u0432\u044b\u043a\u043b\u044e\u0447\u0438|\u043d\u0430\u043f\u0438\u0448\u0438|\u043e\u0442\u043f\u0440\u0430\u0432\u044c|\u043f\u043e\u0437\u0432\u043e\u043d\u0438|\u043d\u0430\u0439\u0434\u0438|\u043f\u043e\u043a\u0430\u0436\u0438)\s+.+$""",RegexOption.IGNORE_CASE)
    private val target = Regex("""(?:\b(?:phone|android|app|vpn|whatsapp|telegram|google|youtube|chrome|browser|flashlight|torch|contact|calendar|alarm|timer|volume|wifi|bluetooth|music|screen|mom|mother|dad)\b|\u0442\u0435\u043b\u0435\u0444\u043e\u043d|\u0444\u043e\u043d\u0430\u0440\u0438\u043a|\u043c\u0430\u043c[\u0430\u0435\u0443]|\u043f\u0440\u0438\u043b\u043e\u0436\u0435\u043d\u0438|\u0431\u0443\u0434\u0438\u043b\u044c\u043d\u0438\u043a)""",RegexOption.IGNORE_CASE)
    fun compound(text:String):Boolean = AgentFirst.chain(text) || Regex("""(?:\b(?:then|after that|and then)\b|\u043f\u043e\u0442\u043e\u043c|\u0437\u0430\u0442\u0435\u043c|\u043f\u043e\u0441\u043b\u0435 \u044d\u0442\u043e\u0433\u043e)\s+""",RegexOption.IGNORE_CASE).containsMatchIn(text)
    fun flashlight(text:String):Boolean? {
        val s=PhoneCommandPrefix.clean(text).trimEnd('.','!','?').trim()
        light.matchEntire(s)?.let { return it.groupValues.drop(1).first{v->v.isNotEmpty()}.equals("on",true) }
        russianLight.matchEntire(s)?.let { return it.groupValues[1].equals("\u0432\u043a\u043b\u044e\u0447\u0438",true) }
        return null
    }
    fun task(text:String, installed:List<Pair<String,String>>):String? {
        GeneralPhoneClient.task(text)?.let{return it}
        val s=PhoneCommandPrefix.clean(text)
        if(s.length !in 1..380 || !action.matches(s))return null
        if(Regex("""^(?:write|draft|compose)\s+(?:an?\s+|the\s+)?(?:essay|poem|story|article|report|letter|code|function)\b""",RegexOption.IGNORE_CASE).containsMatchIn(s))return null
        // Pure writing and general research stay in chat unless a device target is explicit.
        val known=installed.any { (_,label)-> label.length>=3 && s.contains(label,ignoreCase=true) }
        return s.takeIf { target.containsMatchIn(s)||known||launchTarget(s)!=null }
    }
    fun launchTarget(text:String):String? {
        val s=PhoneCommandPrefix.clean(text).trimEnd('?','.','!')
        return Regex("""^(?:turn\s+on|start|enable|\u0432\u043a\u043b\u044e\u0447\u0438)\s+(.{1,80})$""",RegexOption.IGNORE_CASE)
            .matchEntire(s)?.groupValues?.get(1)?.trim()
    }
    const val CAPABILITIES = "You are Terhon on Android. A separate local executor can open installed apps, search the browser, read permitted contacts, prepare message drafts, control the flashlight, volume, alarms and other available phone tools. Do not claim that Terhon has no phone access. This text-only response cannot execute tools itself. Never claim an action happened without executor results."
}

class FlashlightClient(private val on:Boolean):ModelClient {
    private var requested=false
    override suspend fun next(instructions:String,input:List<InputItem>,tools:List<ToolSpec>,onTextDelta:(String)->Unit):ModelTurn {
        if(!requested){
            requested=true
            if(tools.none{it.name=="flashlight"})return ModelTurn("Flashlight tool unavailable on this device.",emptyList(),null)
            return ModelTurn(null,listOf(InputItem.FunctionCall("torch-1","flashlight",buildJsonObject{put("on",on)}.toString())),null)
        }
        val ok=input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output?.startsWith("OK:")==true
        val report=if(ok) "Phone accepted the flashlight ${if(on)"on" else "off"} request." else "Flashlight operation failed or was unavailable."
        return ModelTurn(null,listOf(InputItem.FunctionCall("torch-finish","finish",buildJsonObject{put("summary",report);put("success",ok)}.toString())),null)
    }
}
