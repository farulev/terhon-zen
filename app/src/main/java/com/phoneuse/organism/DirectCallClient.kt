package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ModelClient
import com.phoneuse.model.ModelTurn
import com.phoneuse.model.ToolSpec
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Native phone tool, exactly one request per run. Recipient lookup and confirmation stay on the phone. */
class DirectCallClient(private val recipient: String) : ModelClient {
    private var requested = false
    override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                              onTextDelta: (String) -> Unit): ModelTurn {
        if (!requested) {
            requested = true
            if (tools.none { it.name == "call" })
                return ModelTurn("Native calls are unavailable in this build. Open the Phone app instead.", emptyList(), null)
            return ModelTurn(null, listOf(InputItem.FunctionCall("native-call-1", "call",
                buildJsonObject { put("to",recipient) }.toString())), null)
        }
        // Never retry automatically, never claim that a call connected. Executor records native facts.
        val result = input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output
        val started = result?.startsWith("OK:") == true
        val report = if (started) "The phone reports that a call started." else
            if (FamilyContacts.key(recipient) != null && result?.startsWith("ERROR:") == true)
                "Could not resolve or call the family contact. If several numbers match, choose the correct contact in Settings > Family contacts. No automatic retry."
            else result?.take(1000) ?: "The call could not be verified. No retry was made."
        if (tools.none { it.name == "finish" }) return ModelTurn(report, emptyList(), null)
        return ModelTurn(null,listOf(InputItem.FunctionCall("native-call-finish","finish",
            buildJsonObject { put("summary",report); put("success",started); put("stay_in_app",true) }.toString())),null)
    }

    companion object {
        private val pattern = Regex("^(?:phone:\\s*)?(?:(?:please|can you|could you|would you)\\s+)?(?:open phone(?:\\s+and)?\\s+)?(?:call|dial)\\s+(?:my\\s+)?([^\\r\\n!?]{1,100})[!?]?$",RegexOption.IGNORE_CASE)
        private val ru = Regex("^(?:\\u043f\\u043e\\u0436\\u0430\\u043b\\u0443\\u0439\\u0441\\u0442\\u0430[, ]+)?(?:\\u043f\\u043e\\u0437\\u0432\\u043e\\u043d\\u0438|\\u043d\\u0430\\u0431\\u0435\\u0440\\u0438)\\s+([^\\r\\n!?]{1,100})[!?]?$",RegexOption.IGNORE_CASE)
        private val greeting = Regex("""^(?:hi|hello|hey|\u043f\u0440\u0438\u0432\u0435\u0442|\u0437\u0434\u0440\u0430\u0432\u0441\u0442\u0432\u0443\u0439\u0442\u0435)[,!.\s]+""",RegexOption.IGNORE_CASE)
        fun recipient(text: String): String? {
            val command = PhoneCommandPrefix.clean(text)
            EastAsianCall.recipient(command)?.let { return it }
            val value = (pattern.matchEntire(command) ?: ru.matchEntire(command))?.groupValues?.get(1)?.trim()?.trimEnd('.') ?: return null
            if (value.isBlank() || Regex("\\b(?:and|then|or)\\b",RegexOption.IGNORE_CASE).containsMatchIn(value)) return null
            return when(value.lowercase()) {
                "\u043c\u0430\u043c\u0435" -> "\u043c\u0430\u043c\u0430"
                "\u043f\u0430\u043f\u0435" -> "\u043f\u0430\u043f\u0430"
                else -> value
            }
        }
    }
}
