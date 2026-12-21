package com.phoneuse.voice

import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.phoneuse.app.SettingsStore
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/** Streaming Android STT by default. Local Whisper is a separate, explicit mode. */
class VoiceRecognizer(
    private val context: Context,
    private val onText: (String) -> Unit,
    private val onPartial: (String) -> Unit,
    private val onInterrupted: (String) -> Unit,
    private val onAudioActivity: () -> Unit,
) {
    private val _state = MutableStateFlow(VoiceState())
    val state: StateFlow<VoiceState> = _state.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var timer: Job? = null
    private var stop: AtomicBoolean? = null
    private var recognizer: SpeechRecognizer? = null
    private var session = 0
    private var endedAt = 0L

    @Suppress("UNUSED_PARAMETER")
    fun start(languageTag: String = SpeechLanguages.AUTO,
              waitSeconds: Int = SettingsStore.DEFAULT_DICTATION_WAIT_SECONDS,
              pauseSeconds: Int = waitSeconds) {
        cancel()
        val id = ++session
        emit(VoiceEvent.Start)
        if (FastVoicePolicy.mode(context) == VoiceMode.LOCAL_WHISPER) startWhisper(id)
        else startFast(id, languageTag, false)
    }

    private fun startFast(id: Int, languageTag: String, retried:Boolean) {
        try {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val online = cm?.getNetworkCapabilities(cm.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            val local = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            val strict = FastVoicePolicy.strictVoice(context)
            val services = context.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE),0)
                .map { it.serviceInfo.packageName to it.serviceInfo.name }
            val engine = FastVoicePolicy.select(online,local,strict,services,context.packageName)
            val r = when(engine) {
                VoiceEngine.OnDevice -> SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                is VoiceEngine.Service -> SpeechRecognizer.createSpeechRecognizer(context,ComponentName(engine.packageName,engine.className))
                VoiceEngine.Dialog -> { emit(VoiceEvent.Failed(VoiceError.UNAVAILABLE)); return }
            }
            recognizer = r
            var heard=false
            val automatic=languageTag==SpeechLanguages.AUTO && online && !strict && engine is VoiceEngine.Service && !retried
            val started = SystemClock.elapsedRealtime()
            r.setRecognitionListener(object: RecognitionListener {
                override fun onReadyForSpeech(params:Bundle?) {
                    if(id != session || endedAt != 0L) return
                    emit(VoiceEvent.Ready)
                    Log.i("TerhonSTT","ready_ms="+(SystemClock.elapsedRealtime()-started)+" local="+(engine==VoiceEngine.OnDevice))
                    arm(id,FastVoicePolicy.MAX_RECORD_MS){ finishListening(id) }
                }
                override fun onBeginningOfSpeech() { if(id==session) { heard=true; onAudioActivity() } }
                override fun onRmsChanged(rmsdB:Float) {
                    if(id==session) emit(VoiceEvent.Rms(rmsdB))
                }
                override fun onBufferReceived(buffer:ByteArray?) = Unit
                override fun onEndOfSpeech() { if(id==session) waitFinal(id) }
                override fun onError(error:Int) {
                    if(id!=session)return
                    Log.i("TerhonSTT","error_code=$error local="+(engine==VoiceEngine.OnDevice)+" auto=$automatic")
                    if(FastVoicePolicy.retrySingleLanguage(error,automatic,heard||_state.value.partial.isNotBlank(),retried)){
                        releaseFast()
                        emit(VoiceEvent.Start)
                        val next=session
                        timer=scope.launch { delay(150); if(next==session)startFast(next,SpeechLanguages.baseTag(languageTag,Locale.getDefault()),true) }
                    }else failFast(voiceErrorOf(error))
                }
                override fun onResults(results:Bundle?) {
                    if(id!=session) return
                    val text=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull{it.isNotBlank()}?.trim()
                    if(text.isNullOrBlank()){failFast(VoiceError.NO_MATCH);return}
                    if(endedAt!=0L) Log.i("TerhonSTT","final_ms="+(SystemClock.elapsedRealtime()-endedAt))
                    releaseFast()
                    emit(VoiceEvent.Final(listOf(text)))
                    onText(text)
                }
                override fun onPartialResults(partialResults:Bundle?) {
                    if(id!=session) return
                    val text=partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull{it.isNotBlank()} ?: return
                    emit(VoiceEvent.Partial(text))
                    onPartial(text)
                }
                override fun onEvent(eventType:Int,params:Bundle?) = Unit
            })
            val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,!online || strict || engine==VoiceEngine.OnDevice)
            // Language switching requires downloaded packs; never force it on an offline recognizer.
            SpeechLanguages.apply(intent,if(automatic)languageTag else SpeechLanguages.baseTag(languageTag,Locale.getDefault()))
            Log.i("TerhonSTT","start local="+(engine==VoiceEngine.OnDevice)+" network=$online strict=$strict language="+SpeechLanguages.baseTag(languageTag,Locale.getDefault()))
            arm(id,FastVoicePolicy.START_WAIT_MS){failFast(VoiceError.UNAVAILABLE)}
            r.startListening(intent)
        } catch (_: SecurityException) { failFast(VoiceError.PERMISSION) }
        catch (_: Exception) { failFast(VoiceError.UNAVAILABLE) }
    }
    private fun arm(id:Int, ms:Long, action:()->Unit) {
        timer?.cancel()
        timer=scope.launch { delay(ms); if(id==session) action() }
    }
    private fun waitFinal(id:Int) {
        if(endedAt!=0L) return
        endedAt=SystemClock.elapsedRealtime()
        emit(VoiceEvent.EndOfSpeech)
        arm(id,FastVoicePolicy.FINAL_WAIT_MS) {
            // Do not turn incomplete hypotheses into executable commands.
            failFast(VoiceError.NO_MATCH)
        }
    }
    private fun finishListening(id:Int) {
        if(id!=session || recognizer==null) return
        waitFinal(id)
        try { recognizer?.stopListening() } catch (_:Exception){failFast(VoiceError.AUDIO)}
    }
    private fun releaseFast() {
        session++
        timer?.cancel();timer=null
        val r=recognizer;recognizer=null
        runCatching { r?.cancel() }
        runCatching { r?.destroy() }
        endedAt=0L
    }
    private fun failFast(error:VoiceError) {
        val partial=_state.value.partial
        releaseFast()
        emit(VoiceEvent.Failed(error))
        if(partial.isNotBlank()) onInterrupted(partial)
    }
    private fun startWhisper(id:Int) {
        val flag=AtomicBoolean(false)
        stop=flag
        job=scope.launch {
            var audio:ByteArray?=null
            try {
                audio=WhisperVoice.record(flag) {
                    scope.launch {
                        if(id==session && !flag.get()) {emit(VoiceEvent.Ready);onAudioActivity()}
                    }
                }
                ensureActive()
                if(id!=session)return@launch
                emit(VoiceEvent.EndOfSpeech)
                val text=LocalWhisper.transcribe(context,audio)
                ensureActive()
                if(id==session){emit(VoiceEvent.Final(listOf(text)));onText(text)}
            }catch(e:CancellationException){throw e}
            catch(e:WhisperVoice.Failure){if(id==session)emit(VoiceEvent.Failed(e.reason))}
            catch(_:SecurityException){if(id==session)emit(VoiceEvent.Failed(VoiceError.PERMISSION))}
            catch(_:Exception){if(id==session)emit(VoiceEvent.Failed(VoiceError.AUDIO))}
            finally{audio?.fill(0);if(stop===flag){stop=null;job=null}}
        }
    }
    fun stop() {
        if(!_state.value.listening)return
        if(recognizer!=null){finishListening(session);return}
        stop?.set(true)
        emit(VoiceEvent.EndOfSpeech)
    }
    fun cancel() {
        releaseFast()
        stop?.set(true);stop=null
        job?.cancel();job=null
        emit(VoiceEvent.Reset)
    }
    fun interrupt() {
        val partial=_state.value.partial
        cancel()
        if(partial.isNotBlank())onInterrupted(partial)
    }
    fun fail(error:VoiceError){cancel();emit(VoiceEvent.Start);emit(VoiceEvent.Failed(error))}
    fun clearError(){if(_state.value.phase==VoicePhase.ERROR)emit(VoiceEvent.Reset)}
    fun destroy(){cancel();scope.cancel()}
    private fun emit(event:VoiceEvent){_state.value=_state.value.reduce(event)}
    companion object { const val SERVICE_PAUSE=0 }
}
