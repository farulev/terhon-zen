package com.phoneuse.voice

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class WhisperVoiceTest {
    @Test fun autoAndManualLanguages() {
        assertEquals("auto",WhisperVoice.language("auto"))
        assertEquals("ru",WhisperVoice.language("ru-RU"))
        assertEquals("en",WhisperVoice.language("en-US"))
        assertEquals("ko",WhisperVoice.language("ko-KR"))
        assertEquals("zh",WhisperVoice.language("zh-CN"))
        assertEquals("auto",WhisperVoice.language("invalid"))
    }
    @Test fun validPcmWav() {
        val pcm=byteArrayOf(1,2,3,4)
        val wav=WhisperVoice.wav(pcm)
        val b=ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF",String(wav,0,4))
        assertEquals(40,b.getInt(4))
        assertEquals(1,b.getShort(22).toInt())
        assertEquals(16000,b.getInt(24))
        assertEquals(16,b.getShort(34).toInt())
        assertEquals(4,b.getInt(40))
        assertArrayEquals(pcm,wav.copyOfRange(44,48))
    }
    @Test fun explicitServerFailures() {
        assertEquals(VoiceError.WHISPER_ACCOUNT,WhisperVoice.statusError(401))
        assertEquals(VoiceError.WHISPER_CREDITS,WhisperVoice.statusError(402))
        assertEquals(VoiceError.BUSY,WhisperVoice.statusError(429))
        assertEquals(VoiceError.NO_MATCH,WhisperVoice.statusError(422))
    }
}
