package com.phoneuse.i18n

import android.os.LocaleList
import java.util.Locale

object Lang {
    @Volatile var korean: Boolean = isKorean(Locale.getDefault())
    @Volatile private var selected = Locale.getDefault().language
    fun update(locales: LocaleList) {
        val locale = locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
        select(locale.language)
    }
    fun select(language: String) {
        selected = language
        korean = language == "ko"
    }
    fun isKorean(locale: Locale): Boolean = locale.language == "ko"
    val tag: String get() = if (korean) "ko" else selected.takeIf { it in setOf("en","ru","zh","ja","es","fr","de") } ?: "en"
    val name: String get() = Locale.forLanguageTag(tag).getDisplayLanguage(Locale.ENGLISH)
}
fun tr(en: String, ko: String): String = if (Lang.korean) ko else SettingsTranslations.translate(en, Lang.tag)
fun localized(en: String): String = SettingsTranslations.translate(en, Lang.tag)
