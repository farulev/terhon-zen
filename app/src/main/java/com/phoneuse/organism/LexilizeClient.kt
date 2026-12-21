package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ModelClient
import com.phoneuse.model.ModelTurn
import com.phoneuse.model.ToolSpec
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Handoff one explicitly supplied word/phrase to Lexilize's public Android text receiver.
 * No private database writes, external image download, or guessed Save button.
 */
class LexilizeClient(private val word:String, private val available:Boolean):ModelClient {
    private var turns=0
    override suspend fun next(instructions:String,input:List<InputItem>,tools:List<ToolSpec>,
        onTextDelta:(String)->Unit):ModelTurn {
        fun call(name:String,args:kotlinx.serialization.json.JsonObject):ModelTurn {
            check(tools.any{it.name==name}){"Lexilize tool unavailable: $name"}
            return ModelTurn(null,listOf(InputItem.FunctionCall("lexilize-${++turns}",name,args.toString())),null)
        }
        fun finish(summary:String,stay:Boolean)=call("finish",buildJsonObject {
            put("summary",summary);put("success",false);put("stay_in_app",stay)
        })
        if(turns==0){
            if(!available)return finish("Lexilize is not installed or cannot receive text on this device.",false)
            return call("open_uri",buildJsonObject{put("uri",handoff(word))})
        }
        val result=input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output.orEmpty()
        if(result.startsWith("ERROR")||result.startsWith("CANCELLED")||result.startsWith("STOPPED"))
            return finish("Lexilize could not be opened. No retry or save was attempted.",false)
        val pkg=result.lineSequence().firstOrNull{it.startsWith("app: ")}
            ?.removePrefix("app: ")?.substringBefore(" |")?.trim()
        val visible=pkg==PACKAGE && result.lineSequence().any{
            it.trimStart().startsWith("[") && it.contains(word,ignoreCase=true)
        }
        if(visible)return finish("Word handed to Lexilize. Review the translation and save the card in the app. Saving and images are not automated yet.",true)
        if(turns<3 && tools.any{it.name=="get_screen"})
            return call("get_screen",buildJsonObject{put("screenshot",false)})
        return finish("Text was handed to Android, but the Lexilize draft could not be verified.",pkg==PACKAGE)
    }
    companion object {
        const val PACKAGE="com.lexilize.fc"
        private val commands=listOf(
            Regex("""^(?:please\s+)?(?:add|save)\s+(?:the word\s+)?(.+?)\s+(?:to|in)\s+lexilize(?:\s+flashcards)?$""",RegexOption.IGNORE_CASE),
            Regex("""^(?:\u0434\u043e\u0431\u0430\u0432\u044c|\u0437\u0430\u043d\u0435\u0441\u0438|\u0441\u043e\u0445\u0440\u0430\u043d\u0438)\s+(?:\u0441\u043b\u043e\u0432\u043e\s+)?(.+?)\s+\u0432\s+lexilize(?:\s+flashcards)?$""",RegexOption.IGNORE_CASE)
        )
        fun parse(text:String):String? {
            val word=commands.firstNotNullOfOrNull{it.matchEntire(text.trim())}?.groupValues?.get(1)
                ?.trim()?.trim('"','\u00ab','\u00bb')?.trim() ?:return null
            return word.takeIf{it.length in 1..160 && it.none(Char::isISOControl)}
        }
        fun handoff(word:String):String {
            require(word.length in 1..160 && word.none(Char::isISOControl))
            val encoded=URLEncoder.encode(word,StandardCharsets.UTF_8.name()).replace("+","%20")
            return "intent:#Intent;action=android.intent.action.PROCESS_TEXT;type=text/plain;package=$PACKAGE;S.android.intent.extra.PROCESS_TEXT=$encoded;B.android.intent.extra.PROCESS_TEXT_READONLY=true;end"
        }
    }
}
