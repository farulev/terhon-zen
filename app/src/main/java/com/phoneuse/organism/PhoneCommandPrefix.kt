package com.phoneuse.organism

/** Strip only leading salutations and polite command prefixes.
 * Never strip negation, quotation markers or explanatory question words.
 */
object PhoneCommandPrefix {
    private val greeting = Regex(
        """^(?:hello|hi|hey|\u043f\u0440\u0438\u0432\u0435\u0442|\u0437\u0434\u0440\u0430\u0432\u0441\u0442\u0432\u0443\u0439\u0442\u0435)[,!.\s]+""",
        RegexOption.IGNORE_CASE
    )
    private val courtesy = Regex(
        """^(?:phone:\s*|\u0442\u0435\u043b\u0435\u0444\u043e\u043d:\s*|(?:please|can you|could you|would you)[,\s]+|\u043f\u043e\u0436\u0430\u043b\u0443\u0439\u0441\u0442\u0430[,\s]+|\u043c\u043e\u0436\u0435\u0448\u044c\s+)""",
        RegexOption.IGNORE_CASE
    )
    fun clean(text: String): String {
        var current = text.trim()
        repeat(5) {
            val next = courtesy.replaceFirst(greeting.replaceFirst(current, "").trimStart(), "").trimStart()
            if (next == current) return current.replace(Regex("""^(?:wrire|wtrite)\b""", RegexOption.IGNORE_CASE), "write")
            current = next
        }
        return current
    }
}
