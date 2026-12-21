package com.phoneuse.voice

import com.phoneuse.app.VoiceLanguage
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class SpeechLanguagesTest {
    @Test fun autoUsesFourLanguagesOnSupportedAndroid() {
        assertEquals(setOf("en-US","ru-RU","ko-KR","zh-CN"),SpeechLanguages.supported.toSet())
        assertTrue(SpeechLanguages.automatic("auto",34))
        assertTrue(SpeechLanguages.automatic("auto",36))
        assertFalse(SpeechLanguages.automatic("auto",33))
        assertFalse(SpeechLanguages.automatic("en-US",36))
    }
    @Test fun languageTagsAndOlderAndroidFallback() {
        assertEquals("auto",speechLanguageTag(VoiceLanguage.AUTO,Locale.US))
        assertEquals("zh-CN",speechLanguageTag(VoiceLanguage.CHINESE,Locale.US))
        assertEquals("ru-RU",SpeechLanguages.baseTag("auto",Locale("ru")))
        assertEquals("ko-KR",SpeechLanguages.baseTag("auto",Locale.KOREA))
        assertEquals("zh-CN",SpeechLanguages.baseTag("auto",Locale.CHINA))
        assertEquals("en-US",SpeechLanguages.baseTag("auto",Locale.JAPAN))
        assertEquals("en-US",SpeechLanguages.baseTag("en-US",Locale.KOREA))
    }
}
