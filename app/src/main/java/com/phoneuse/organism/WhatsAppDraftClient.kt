package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ModelClient
import com.phoneuse.model.ModelTurn
import com.phoneuse.model.ToolSpec
import com.phoneuse.phone.Recipient
import kotlinx.serialization.json.*
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Resolve locally; verify the draft and, for an explicit send, use the executor confirmation gate. */
class WhatsAppDraftClient(
    private val request: Request,
    private val packages: List<String>,
    private val resolve: suspend (String) -> Recipient,
) : ModelClient {
    data class Request(val app: String, val recipient: String, val message: String, val sendRequested:Boolean=false)
    private var turns = 0
    private var stage = 0
    private var candidates = emptyList<Recipient.Found>()
    private var selectedPackage: String? = null
    private var selected: Recipient.Found? = null
    private var beforeBubbles = 0

    override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                              onTextDelta: (String) -> Unit): ModelTurn {
        val offered = tools.map { it.name }.toSet()
        fun call(name:String,args:JsonObject):ModelTurn {
            check(name in offered)
            return ModelTurn(null,listOf(InputItem.FunctionCall("wa-draft-${++turns}",name,args.toString())),null)
        }
        fun finish(text:String,ok:Boolean=false,stay:Boolean=false):ModelTurn =
            call("finish",buildJsonObject { put("summary",text);put("success",ok);put("stay_in_app",stay) })
        fun ask(question:String,options:List<String>):ModelTurn = call("ask_user",buildJsonObject {
            put("question",question)
            put("options",JsonArray(options.map(::JsonPrimitive)))
        })
        fun open():ModelTurn {
            val p=selectedPackage ?: return finish("WhatsApp is unavailable.")
            val number=selected?.number ?: return finish("Choose a contact first.")
            val uri=draftUri(p,number,request.message)
                ?: return finish("The contact needs a full international phone number (starting with +).")
            stage=3
            return call("open_uri",buildJsonObject { put("uri",uri) })
        }
        val result=input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output.orEmpty()
        if(stage==0) {
            if(packages.isEmpty())return finish("WhatsApp is not installed on this device.")
            if(packages.size!=1) {
                stage=1
                return ask("Which WhatsApp app?",packages.map(::appLabel)+"Cancel")
            }
            selectedPackage=packages.single()
        }
        if(stage==1) {
            val choice=result.removePrefix("User answered: ").trim()
            selectedPackage=packages.singleOrNull { appLabel(it)==choice }
            if(selectedPackage==null)return finish("Cancelled. No message sent.")
        }
        if(stage<=1) {
            when(val r=resolve(request.recipient)) {
                Recipient.NeedsContacts -> return finish("Allow contact access, then try again.")
                is Recipient.Unclear -> candidates=r.candidates
                is Recipient.Found -> candidates=listOf(r)
            }
            if(candidates.isEmpty())return finish("Contact not resolved. Use the exact contact name or international number.")
            if(candidates.size>8)return finish("Several numbers match. Choose the exact family contact in Settings > Family contacts, then retry.")
            stage=2
            return ask("Open WhatsApp draft: ${request.message}",candidates.map { it.shown }+"Cancel")
        }
        if(stage==2) {
            val answer=result.removePrefix("User answered: ").trim()
            selected=candidates.singleOrNull { it.shown==answer }
            if(selected==null)return finish("Cancelled. No message sent.")
            return open()
        }
        if(result.startsWith("CANCELLED")||result.startsWith("STOPPED"))
            return finish("Stopped before verification. Do not retry until you check the chat.")
        if(stage>=10){
            if(result.startsWith("ERROR"))return finish("Send outcome uncertain. Check the chat; not retried.",false,true)
            if(stage==10){
                stage=11
                return call("get_screen",buildJsonObject{put("screenshot",false)})
            }
            val packageOk=screenPackage(result)==selectedPackage
            val appeared=packageOk && exactBubbles(result,request.message)>beforeBubbles && !draftVisible(result,request.message)
            if(appeared)return finish("A new matching message appeared in the chat after the confirmed send. Delivery/read receipt not verified.",true,true)
            if(stage<14){stage++;kotlinx.coroutines.delay(750);return call("get_screen",buildJsonObject{put("screenshot",false)})}
            return finish("Send was attempted, but a new message could not be verified. No automatic resend.",false,true)
        }
        if(result.startsWith("ERROR"))
            return finish("WhatsApp draft could not be opened. No message sent.")
        val pkg=result.lineSequence().firstOrNull{it.startsWith("app: ")}
            ?.removePrefix("app: ")?.substringBefore(" |")?.trim()
        val visible=pkg==selectedPackage && result.lineSequence().any{
            it.trimStart().startsWith("[") && it.contains(request.message,ignoreCase=false) && it.contains("editable")
        }
        if(visible && request.sendRequested && "tap" in offered && "get_screen" in offered){
            val index=sendIndex(result)
            if(index!=null && draftVisible(result,request.message)){
                beforeBubbles=exactBubbles(result,request.message)
                stage=10
                return call("tap",buildJsonObject{
                    put("index",index);put("risk","send")
                    put("effect","Send to " + (selected?.shown ?: request.recipient).take(45))
                })
            }
        }
        if(visible && !request.sendRequested)return finish("Draft opened in WhatsApp. Check the recipient and tap Send yourself. No message sent.",true,true)
        if(stage<6 && "get_screen" in offered){
            stage++
            kotlinx.coroutines.delay(750)
            return call("get_screen",buildJsonObject{put("screenshot",false)})
        }
        return finish("Android accepted the WhatsApp draft request, but the draft could not be verified. No message sent.",false,pkg==selectedPackage)
    }

    companion object {
        private fun screenPackage(screen:String)=screen.lineSequence().firstOrNull{it.startsWith("app: ")}?.removePrefix("app: ")?.substringBefore(" |")?.trim()
        private fun nodeLabel(line:String)=line.substringAfter('"',"").substringBefore('"',"")
        private fun draftVisible(screen:String,message:String)=screen.lineSequence().any{
            it.trimStart().startsWith("[") && " editable" in it && nodeLabel(it)==message
        }
        private fun exactBubbles(screen:String,message:String)=screen.lineSequence().count{
            it.trimStart().startsWith("[") && " editable" !in it && nodeLabel(it)==message
        }
        fun sendIndex(screen:String):Int? = screen.lineSequence().filter{
            it.trimStart().startsWith("[") && " clickable" in it && " disabled" !in it &&
            nodeLabel(it).lowercase(java.util.Locale.ROOT) in setOf("send","\u043e\u0442\u043f\u0440\u0430\u0432\u0438\u0442\u044c","\ubcf4\ub0b4\uae30")
        }.mapNotNull{it.trimStart().substringAfter("[").substringBefore("]").toIntOrNull()}.toList().singleOrNull()
        private val app = """(whatsapp(?: business)?)"""
        private val structured = Regex("""^open\s+$app\s+and\s+(?:write|message|text|say)\s+(?:to\s+)?([^:\r\n]{1,100}):\s*(.{1,1000})$""",RegexOption.IGNORE_CASE)
        private val family = Regex("""^open\s+$app\s+and\s+(?:say|tell|message|text)\s+(?:to\s+)?(?:my\s+)?(mom|mother|mum|dad|father|brother|sister|grandmother|grandfather|wife|husband)\s+(.{1,1000})$""",RegexOption.IGNORE_CASE)
        private val tell = Regex("""^(?:say|send)\s+(.{1,1000}?)\s+to\s+(?:my\s+)?(mom|mother|mum|dad|father|brother|sister|grandmother|grandfather|wife|husband)\s+(?:on|in|via)\s+$app$""",RegexOption.IGNORE_CASE)
        fun parse(text:String):Request? {
            val clean=PhoneCommandPrefix.clean(text)
            if(DeviceIntent.compound(clean))return null
            val explicit=Regex("""^(?:send|write|\u043e\u0442\u043f\u0440\u0430\u0432\u044c|\u043d\u0430\u043f\u0438\u0448\u0438)\s+(?:to\s+)?(.{1,100}?)\s+(?:in|on|via|\u0432|\u0447\u0435\u0440\u0435\u0437)\s+$app\s*:\s*(.{1,80})$""",RegexOption.IGNORE_CASE).matchEntire(clean)
            if(explicit!=null){
                val recipient=explicit.groupValues[1].trim()
                val message=explicit.groupValues[3].trim()
                if(message.isNotEmpty() && message.none(Char::isISOControl))
                    return Request(explicit.groupValues[2],ContactRoles.key(recipient)?:recipient,message,true)
            }
            val r=(structured.matchEntire(clean)?:family.matchEntire(clean))?.let{
                Request(it.groupValues[1],it.groupValues[2].trim(),it.groupValues[3].trim())
            } ?: tell.matchEntire(clean)?.let{
                Request(it.groupValues[3],it.groupValues[2].trim(),it.groupValues[1].trim())
            } ?: Regex("""^(?:write|message|text|say|tell|\u043d\u0430\u043f\u0438\u0448\u0438)\s+(?:to\s+)?(?:my\s+)?([^\s:]+)[:\s]+(.{1,1000})$""",RegexOption.IGNORE_CASE)
                .matchEntire(clean)?.let {
                    val role=ContactRoles.key(it.groupValues[1]) ?: return@let null
                    Request("WhatsApp",role,it.groupValues[2].trim())
                } ?: return null
            return r.takeIf{it.recipient.isNotBlank()&&it.message.isNotBlank()&&it.message.none(Char::isISOControl)}
        }
        private fun appLabel(pkg:String)=if(pkg=="com.whatsapp.w4b")"WhatsApp Business" else "WhatsApp"
        fun draftUri(pkg:String,number:String,message:String):String? {
            if(pkg !in setOf("com.whatsapp","com.whatsapp.w4b") || !Regex("""\+[1-9][0-9]{6,14}""").matches(number))return null
            if(message.length !in 1..1000 || message.any(Char::isISOControl))return null
            val encoded=URLEncoder.encode(message,StandardCharsets.UTF_8.name()).replace("+","%20")
            return "intent://send?phone=${number.drop(1)}&text=$encoded#Intent;scheme=whatsapp;action=android.intent.action.VIEW;package=$pkg;end"
        }
    }
}
