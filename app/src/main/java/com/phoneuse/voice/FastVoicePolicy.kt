package com.phoneuse.voice

import android.content.Context

enum class VoiceMode { FAST, LOCAL_WHISPER }

object FastVoicePolicy {
    const val FINAL_WAIT_MS = 2000L
    const val START_WAIT_MS = 4000L
    const val MAX_RECORD_MS = 30000L
    fun mode(c: Context): VoiceMode =
        if(c.getSharedPreferences("terhon_voice_mode",Context.MODE_PRIVATE).getBoolean("whisper",false))
            VoiceMode.LOCAL_WHISPER else VoiceMode.FAST
    fun setMode(c: Context, mode: VoiceMode) {
        c.getSharedPreferences("terhon_voice_mode",Context.MODE_PRIVATE).edit()
            .putBoolean("whisper",mode==VoiceMode.LOCAL_WHISPER).apply()
    }

    fun strictVoice(c:Context):Boolean =
        c.getSharedPreferences("terhon_voice_mode",Context.MODE_PRIVATE).getBoolean("strict_voice",false)
    fun setStrictVoice(c:Context,v:Boolean) {
        c.getSharedPreferences("terhon_voice_mode",Context.MODE_PRIVATE).edit().putBoolean("strict_voice",v).apply()
    }
    fun retrySingleLanguage(code:Int,automatic:Boolean,heard:Boolean,retried:Boolean)=
        code in 12..13 && automatic && !heard && !retried
    /** Prefer the normal streaming service online. Offline, use the actual on-device service
     * where available; otherwise ask the selected Android provider for offline recognition.
     * Strict offline privacy mode never uses a network-capable recognizer.
     */
    fun select(online:Boolean, onDevice:Boolean, strictOffline:Boolean,
               services:List<Pair<String,String>>, ownPackage:String):VoiceEngine {
        if(strictOffline) return if(onDevice) VoiceEngine.OnDevice else VoiceEngine.Dialog
        if(!online && onDevice) return VoiceEngine.OnDevice
        // Do not hand microphone data to arbitrary installed assistants.
        val approved=services.filter{it.first in PREFERRED_RECOGNIZERS}
        return pickVoiceEngine(approved,ownPackage,onDevice)
    }
}
