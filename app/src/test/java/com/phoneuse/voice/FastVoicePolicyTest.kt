package com.phoneuse.voice

import org.junit.Assert.*
import org.junit.Test

class FastVoicePolicyTest {
    private val own="com.terhon.phoneuse"
    private val google="com.google.android.tts" to "RecognitionService"
    private val services=listOf(own to "StubRecognitionService","other.assistant" to "Service",google)
    @Test fun onlineUsesKnownStreamingProvider(){
        assertEquals(VoiceEngine.Service(google.first,google.second),FastVoicePolicy.select(true,true,false,services,own))
    }
    @Test fun offlinePrefersOnDevice(){
        assertEquals(VoiceEngine.OnDevice,FastVoicePolicy.select(false,true,false,services,own))
    }
    @Test fun offlineWithoutDedicatedServiceUsesOfflinePreference(){
        assertEquals(VoiceEngine.Service(google.first,google.second),FastVoicePolicy.select(false,false,false,services,own))
    }
    @Test fun privacyModeCannotUseNetworkProvider(){
        assertEquals(VoiceEngine.OnDevice,FastVoicePolicy.select(true,true,true,services,own))
        assertEquals(VoiceEngine.Dialog,FastVoicePolicy.select(true,false,true,services,own))
    }
    @Test fun noUnknownAssistantAndBoundedFinalWait(){
        assertEquals(VoiceEngine.Dialog,FastVoicePolicy.select(true,false,false,services.dropLast(1),own))
        assertEquals(2000L,FastVoicePolicy.FINAL_WAIT_MS)
    }
}
