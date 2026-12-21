package com.phoneuse.organism

import java.util.Locale

/** alpha121: "focus 25 minutes <what for>" chat command. Pure parsing, no Android classes, so it is unit-testable. */
object FocusCommand {
    enum class Kind { ANALYTIC, CREATIVE, ADHD, CALM, GENERAL, SILENT }
    data class Request(val minutes: Int, val kind: Kind, val stop: Boolean = false)

    private val opts = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    private const val NAME = "(?:фокус|focus)(?:[ -]?сесси\\w*|\\s+session|\\s+mode)?"
    private val start = Regex(
        "(?U)^(?:(?:пожалуйста|включи|запусти|начни|давай|please|start|begin)\\s+)*(?:режим\\s+)?" + NAME +
            "\\s*(?:на\\s+|for\\s+)?(\\d{1,3})\\s*(минут\\w*|мин\\.?|minutes?|min|час\\w*|hours?|h)\\b\\s*[:,.\\-]?\\s*(.*)$",
        opts,
    )
    private val stopVerb = Regex("(?U)^(?:выключи|останови|заверши|отмени|прекрати|stop|end|cancel)\\s+(?:режим\\s+)?" + NAME + "[.!]?$", opts)
    private val stopWord = Regex("(?U)^" + NAME + "\\s+(?:стоп|stop|хватит|конец|end)[.!]?$", opts)

    fun parse(text: String): Request? {
        val s = text.trim().trimEnd('?', '!')
        if (s.length !in 4..400) return null
        if (stopVerb.matches(s) || stopWord.matches(s)) return Request(0, Kind.GENERAL, stop = true)
        val m = start.matchEntire(s) ?: return null
        val n = m.groupValues[1].toIntOrNull() ?: return null
        val unit = m.groupValues[2].lowercase(Locale.ROOT)
        val minutes = if (unit.startsWith("час") || unit.startsWith("hour") || unit == "h") n * 60 else n
        if (minutes !in 5..180) return null
        return Request(minutes, kind(m.groupValues[3]))
    }

    fun kind(rest: String): Kind {
        val t = rest.lowercase(Locale.ROOT)
        fun has(vararg k: String) = k.any { t.contains(it) }
        return when {
            has("сдвг", "adhd", "внимани") -> Kind.ADHD
            has("без звука", "тихо", "silent", "no sound", "without sound") -> Kind.SILENT
            has("стресс", "успок", "расслаб", "тревог", "calm", "relax", "stress", "anxi") -> Kind.CALM
            has("творч", "идеи", "идея", "дизайн", "писат", "сочин", "музык", "рисов", "придум", "creativ", "idea", "design", "writ", "compos", "brainstorm", "music", "draw") -> Kind.CREATIVE
            has("математ", "расч", "счёт", "счет", "задач", "учёб", "учеб", "экзамен", "урок", "анализ", "код", "программ", "math", "study", "exam", "calcul", "analy", "homework", "code", "дз") -> Kind.ANALYTIC
            else -> Kind.GENERAL
        }
    }
}
