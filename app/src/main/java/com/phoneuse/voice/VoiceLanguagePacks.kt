package com.phoneuse.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import java.util.Locale

object VoiceLanguagePacks {
    data class Status(val installed:List<String>,val downloadable:List<String>,val pending:List<String>)
    fun matchingLanguage(requested:String,installed:List<String>):String? {
        return installed.firstOrNull{it.equals(requested,true)}
            ?: installed.firstOrNull{Locale.forLanguageTag(it).language==Locale.forLanguageTag(requested).language}
    }
    fun intent(tag:String)=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE,tag)
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)

    suspend fun status(context:Context,tag:String):Status?=withContext(Dispatchers.Main.immediate) {
        if(Build.VERSION.SDK_INT<33 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context))return@withContext null
        val r=SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        try {
            withTimeoutOrNull(2500L){
                suspendCancellableCoroutine<Status?> { c ->
                    try {
                        r.checkRecognitionSupport(intent(tag),context.mainExecutor,object:RecognitionSupportCallback{
                            override fun onSupportResult(s:RecognitionSupport){
                                if(c.isActive)c.resume(Status(s.installedOnDeviceLanguages,s.supportedOnDeviceLanguages,s.pendingOnDeviceLanguages))
                            }
                            override fun onError(error:Int){if(c.isActive)c.resume(null)}
                        })
                    } catch(_:Exception){if(c.isActive)c.resume(null)}
                }
            }
        }finally{r.destroy()}
    }
    /** Explicit user tap only. The Android speech provider owns the transfer. */
    fun download(context:Context,tag:String):Boolean {
        if(Build.VERSION.SDK_INT<33 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context))return false
        val r=SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        return try{
            r.triggerModelDownload(intent(tag))
            // Let the provider accept the request before releasing the binding.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({r.destroy()},3000)
            true
        }catch(_:Exception){r.destroy();false}
    }
}
