package com.phoneuse.voice

import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import java.util.Locale

/** Auto is an internal sentinel, never passed to Android as a BCP-47 tag. */
object SpeechLanguages {
    const val AUTO = "auto"
    val supported = listOf("en-US", "ru-RU", "ko-KR", "zh-CN")
    fun automatic(tag: String, sdk: Int): Boolean = tag == AUTO && sdk >= 34
    fun baseTag(tag: String, device: Locale): String {
        if (tag != AUTO) return tag
        return supported.firstOrNull { Locale.forLanguageTag(it).language == device.language } ?: "en-US"
    }
    fun apply(intent: Intent, tag: String, sdk: Int = Build.VERSION.SDK_INT, device: Locale = Locale.getDefault()): Intent {
        val base = baseTag(tag, device)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, base)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, base)
        if (automatic(tag, sdk)) {
            intent.putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
            intent.putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES, ArrayList(supported))
            intent.putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
            intent.putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES, ArrayList(supported))
        }
        return intent
    }
}
