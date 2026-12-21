package com.phoneuse.organism

import java.util.Locale

/** Explicit, bounded device commands. No model output is trusted as authorization. */
object LocalPhoneCommand {
    sealed interface Command {
        data class Open(val app: String) : Command
        data class Draft(val app: String, val recipient: String, val message: String) : Command
    }
    private val draft = Regex("^(?:открой|open)\\s+(WhatsApp(?: Business)?|Telegram)\\s+(?:и\\s+напиши|and\\s+(?:write|message|text))\\s+([^:\\r\\n]{1,100}):\\s*(.{1,2000})$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val open = Regex("^(?:открой|запусти|open|launch)\\s+([^\\r\\n]{1,80})$", RegexOption.IGNORE_CASE)
    // Conservative natural-language prefixes. Questions about how to use an app are not commands.
    private val courtesy = Regex("^(?:please\\s+|can you\\s+|could you\\s+|would you\\s+|\\u043f\\u043e\\u0436\\u0430\\u043b\\u0443\\u0439\\u0441\\u0442\\u0430[, ]+|\\u043c\\u043e\\u0436\\u0435\\u0448\\u044c\\s+)+", RegexOption.IGNORE_CASE)
    private fun normalizeName(s: String) = s.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
    fun parse(text: String): Command? {
        val clean = PhoneCommandPrefix.clean(text).trimEnd('?')
        draft.matchEntire(clean)?.let {
            return Command.Draft(it.groupValues[1], it.groupValues[2].trim(), it.groupValues[3])
        }
        val app = open.matchEntire(clean)?.groupValues?.get(1)?.trim()?.trimEnd('.', '!') ?: return null
        if (app.contains(Regex("\\s+(?:и|and|then|затем)\\s+", RegexOption.IGNORE_CASE))) return null
        return Command.Open(app)
    }
    fun matchingPackages(app: String, installed: List<Pair<String, String>>): List<String> {
        val key = app.trim().lowercase(Locale.ROOT)
        val aliases = when (key) {
            "whatsapp", "ватсап", "вотсап" -> setOf("com.whatsapp", "com.whatsapp.w4b")
            "whatsapp business" -> setOf("com.whatsapp.w4b")
            "google play", "google play store", "play store", "play market", "goofle play",
            "\u0433\u0443\u0433\u043b \u043f\u043b\u0435\u0439", "\u043f\u043b\u0435\u0439 \u043c\u0430\u0440\u043a\u0435\u0442" -> setOf("com.android.vending")
            "google" -> setOf("com.google.android.googlequicksearchbox")
            "youtube", "you tube" -> setOf("com.google.android.youtube")
            "chrome", "google chrome" -> setOf("com.android.chrome")
            "google maps" -> setOf("com.google.android.apps.maps")
            "gmail", "google mail" -> setOf("com.google.android.gm")
            "telegram", "телеграм" -> setOf("org.telegram.messenger", "org.telegram.messenger.web")
            "lexilize", "lexilize flashcards" -> setOf("com.lexilize.fc")
            "kiwix" -> setOf("org.kiwix.kiwixmobile", "org.kiwix.kiwixmobile.standalone")
            "wikimed" -> setOf("org.kiwix.kiwixcustomwikimed")
            else -> emptySet()
        }
        val known = installed.filter { (pkg, _) -> pkg in aliases || pkg == key }.map { it.first }.distinct()
        if (known.isNotEmpty()) return known
        return installed.filter { (_, label) -> (normalizeName(label) == normalizeName(key) || (normalizeName(key).length >= 5 && normalizeName(label).removeSuffix("vpn") == normalizeName(key))) && normalizeName(key).isNotEmpty() }
            .map { it.first }.distinct()
    }
}
