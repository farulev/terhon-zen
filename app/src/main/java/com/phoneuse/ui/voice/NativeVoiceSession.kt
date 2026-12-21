package com.phoneuse.ui.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import androidx.core.content.ContextCompat
import com.phoneuse.organism.BotConnection
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject

/**
 * Native speech-to-speech call. The private speech server speaks the speech.cpp
 * /v1/dialogue protocol: raw PCM16 audio in and out, optional model text events.
 * No recognizer, text chat model, Android speech synthesizer or recorded file.
 * A session owns all microphone and playback resources and ends on disconnect.
 */
internal class NativeVoiceSession(context:Context,private val mode:String="chat",private val callTest:Boolean=false,private val callPurpose:String=""){
    private val app=context.applicationContext
    data class State(val phase:String="Connecting",val text:String="",val level:Float=0f,val engine:String="",val cameraFrames:Int=0)
    private val mutable=MutableStateFlow(State())
    val state=mutable.asStateFlow()
    private val task=MutableStateFlow<String?>(null)
    val pendingTask=task.asStateFlow()
    fun dismissTask(){task.value=null}
    private val closed=AtomicBoolean(false)
    private val started=AtomicBoolean(false)
    private val retries=AtomicInteger(0)
    @Volatile private var outputUntil=0L
    private val sent=AtomicInteger(0)
    private val received=AtomicInteger(0)
    private val output=ArrayBlockingQueue<ByteArray>(128)
    private val flushAudio=AtomicBoolean(false)
    private val audioLock=Any()
    private val wsLock=Any()
    private var lastImageAt=0L
    @Volatile private var ws:WebSocket?=null
    private var recorder:AudioRecord?=null
    private var player:AudioTrack?=null
    private var speakerRoute:SpeakerRoute?=null

    /** This route belongs only to a normal Terhon voice conversation, never a SIM call. */
    @Suppress("DEPRECATION")
    private class SpeakerRoute(private val audio:AudioManager){
        private var acquired=false
        private var oldSpeaker=false
        fun open(){
            check(audio.mode==AudioManager.MODE_NORMAL){"Another call is using audio"}
            oldSpeaker=audio.isSpeakerphoneOn
            audio.mode=AudioManager.MODE_IN_COMMUNICATION
            acquired=true
            try{
                if(Build.VERSION.SDK_INT>=31){
                    val speaker=audio.availableCommunicationDevices.firstOrNull{
                        it.type==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    } ?: error("Loudspeaker unavailable")
                    check(audio.setCommunicationDevice(speaker)){"Speaker route rejected"}
                }else audio.isSpeakerphoneOn=true
                android.util.Log.i("TerhonVoice","Requested built-in loudspeaker")
            }catch(e:Exception){close();throw e}
        }
        fun close(){
            if(!acquired)return
            acquired=false
            if(Build.VERSION.SDK_INT>=31)runCatching{audio.clearCommunicationDevice()}
            else if(audio.mode==AudioManager.MODE_IN_COMMUNICATION)runCatching{audio.isSpeakerphoneOn=oldSpeaker}
            if(audio.mode==AudioManager.MODE_IN_COMMUNICATION)runCatching{audio.mode=AudioManager.MODE_NORMAL}
        }
    }

    companion object{
        private const val RATE=16000
        private const val OUTPUT_RATE=24000
        private const val FRAME=640
        private const val BYTES=FRAME*2
        private val client=OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false)
            .connectTimeout(12,TimeUnit.SECONDS).readTimeout(0,TimeUnit.SECONDS)
            .pingInterval(10,TimeUnit.SECONDS).build()
    }

    fun connect(language:String){
        if(closed.get())return
        if(ContextCompat.checkSelfPermission(app,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            stop("Microphone permission required");return
        }
        try{
            val cfg=BotConnection.config(app) ?: error("Private voice server is not paired")
            val request=Request.Builder().url(cfg.endpoint+"/voice/gemini")
                .header("Authorization","Bearer "+cfg.token).build()
            val lang=if(language in setOf("ru","en","ko","zh","ja","fr","es","pt","de"))language else "auto"
            synchronized(wsLock){
                if(closed.get())return
                ws=client.newWebSocket(request,object:WebSocketListener(){
                    override fun onOpen(socket:WebSocket,response:Response){
                        if(closed.get()){socket.cancel();return}
                        val start=JSONObject().put("type","start").put("sample_rate",RATE)
                            .put("max_seconds",120).put("mode",mode)
                        if(callTest&&callPurpose.isNotBlank()){
                            start.put("mode","phone_call").put("purpose",callPurpose.take(1000))
                        }
                        if(lang!="auto")start.put("language",lang)
                        if(!socket.send(start.toString()))stop("Voice connection lost")
                    }
                    override fun onMessage(socket:WebSocket,text:String){
                        if(closed.get() || ws!==socket)return
                        try{
                            val event=JSONObject(text)
                            when(event.getString("type")){
                                "started"->{
                                    require(event.getInt("input_rate")==RATE && event.getInt("sample_rate")==OUTPUT_RATE)
                                    if(started.compareAndSet(false,true)){
                                        mutable.value=State("Listening",engine=event.optString("model","Gemini Live"))
                                        Thread({runAudio(socket)},"terhon-voice-mic").start()
                                    }
                                }
                                "text"->{
                                    val prev=mutable.value
                                    mutable.value=prev.copy(text=(prev.text+event.optString("text")).takeLast(600))
                                }
                                "image_received"->mutable.value=mutable.value.copy(cameraFrames=mutable.value.cameraFrames+1)
                                "task_proposal"->{if(mode in setOf("agent","bot") && task.value==null){val goal=event.optString("goal").trim();if(goal.length in 1..600)task.value=goal}}
                                "interrupted"->{output.clear();flushAudio.set(true);outputUntil=0;mutable.value=mutable.value.copy(phase="Listening")}
                                "end"->stop("Call ended")
                                "error"->{
                                    if(!started.get() && event.optBoolean("retryable",false) && retries.getAndIncrement()<2){
                                        socket.cancel();retry(language)
                                    }else stop(event.optString("message","Voice model interrupted"))
                                }
                            }
                        }catch(_:Exception){stop("Invalid voice response")}
                    }
                    override fun onMessage(socket:WebSocket,bytes:ByteString){
                        if(closed.get() || ws!==socket)return
                        if(!started.get() || bytes.size<=0 || bytes.size>3840 || bytes.size%2!=0){stop("Invalid voice frame");return}
                        received.incrementAndGet()
                        if(!output.offer(bytes.toByteArray()))stop("Voice playback fell behind")
                    }
                    override fun onClosing(socket:WebSocket,code:Int,reason:String){if(ws===socket)stop("Call ended")}
                    override fun onClosed(socket:WebSocket,code:Int,reason:String){if(ws===socket)stop("Call ended")}
                    override fun onFailure(socket:WebSocket,t:Throwable,response:Response?){
                        if(closed.get() || ws!==socket){response?.close();return}
                        val code=response?.code
                        response?.close()
                        if(!started.get() && (code==null || code==503 || code==429) && retries.getAndIncrement()<2){retry(language);return}
                        stop(when(code){401->"Voice server authorization failed";429->"Voice calls busy";503->"Voice gateway unavailable";else->"Voice connection interrupted"})
                    }
                })
            }
        }catch(e:Exception){stop(e.message?.take(100) ?: "Voice server unavailable")}
    }

    private fun retry(language:String){
        mutable.value=mutable.value.copy(phase="Reconnecting",level=0f)
        Thread({
            Thread.sleep(1000L*retries.get().coerceAtLeast(1))
            if(!closed.get() && !started.get())connect(language)
        },"terhon-voice-retry").start()
    }

    @SuppressLint("MissingPermission")
    private fun runAudio(socket:WebSocket){
        var input:AudioRecord?=null
        var echo:AcousticEchoCanceler?=null
        try{
            if(!callTest)synchronized(audioLock){
                if(closed.get())return
                val route=SpeakerRoute(app.getSystemService(AudioManager::class.java))
                try{route.open();speakerRoute=route}catch(e:Exception){
                    stop(e.message?.take(100) ?: "Speaker unavailable");return
                }
            }
            val minimum=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
            require(minimum>0)
            val rec=AudioRecord.Builder().setAudioSource(if(callTest)MediaRecorder.AudioSource.MIC else MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
                .setBufferSizeInBytes(maxOf(minimum,BYTES*4)).build()
            input=rec
            require(rec.state==AudioRecord.STATE_INITIALIZED)
            if(AcousticEchoCanceler.isAvailable())echo=runCatching{AcousticEchoCanceler.create(rec.audioSessionId)?.also{it.enabled=true}}.getOrNull()
            synchronized(audioLock){if(closed.get())return;recorder=rec;rec.startRecording()}
            Thread({playAudio()},"terhon-voice-output").start()
            val samples=ShortArray(FRAME)
            var callReady=false
            while(!closed.get()){
                if(callTest){
                    val audio=app.getSystemService(android.media.AudioManager::class.java)
                    if(audio.mode!=android.media.AudioManager.MODE_IN_CALL){stop("Phone call ended");break}
                    if(rec.activeRecordingConfiguration?.isClientSilenced==true){stop("Android blocked microphone during call");break}
                }
                var n=0
                while(n<FRAME && !closed.get()){
                    val count=rec.read(samples,n,FRAME-n,AudioRecord.READ_BLOCKING)
                    if(count<=0)throw IllegalStateException("Microphone interrupted")
                    n+=count
                }
                if(closed.get())break
                if(callTest&&!callReady){
                    if(rec.activeRecordingConfiguration?.isClientSilenced==true){stop("Android blocked microphone during call");break}
                    callReady=true
                    if(!socket.send(JSONObject().put("type","call_ready").toString())){stop("Voice connection lost");break}
                }
                // One bounded JPEG may share the socket with the microphone frames.
                if(socket.queueSize()>192*1024L){stop("Network too slow for audio");break}
                val bytes=ByteBuffer.allocate(BYTES).order(ByteOrder.LITTLE_ENDIAN)
                for(x in samples)bytes.putShort(x)
                if(!socket.send(bytes.array().toByteString())){stop("Voice connection lost");break}
                val level=(samples.maxOf{kotlin.math.abs(it.toInt())}/32768f).coerceIn(0f,1f)
                if(!closed.get() && System.nanoTime()>outputUntil)mutable.value=mutable.value.copy(phase="Listening",level=level)
            }
        }catch(_:Exception){if(!closed.get())stop("Microphone unavailable")}
        finally{
            synchronized(audioLock){
                if(recorder===input)recorder=null
                runCatching{input?.stop()}
                runCatching{echo?.release()}
                runCatching{input?.release()}
            }
        }
    }

    private fun playAudio(){
        var track:AudioTrack?=null
        try{
            val min=AudioTrack.getMinBufferSize(OUTPUT_RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT)
            require(min>0)
            val out=AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(if(callTest)AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(OUTPUT_RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(min,7680)).setTransferMode(AudioTrack.MODE_STREAM).build()
            track=out
            require(out.state==AudioTrack.STATE_INITIALIZED)
            out.setVolume(1f)
            synchronized(audioLock){if(closed.get())return;player=out;out.play()}
            while(!closed.get()){
                if(flushAudio.getAndSet(false)){out.pause();out.flush();if(!closed.get())out.play()}
                val frame=output.poll(100,TimeUnit.MILLISECONDS) ?: continue
                val pcm=ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN)
                var peak=0
                while(pcm.remaining()>=2)peak=maxOf(peak,kotlin.math.abs(pcm.short.toInt()))
                outputUntil=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(180)
                if(!closed.get())mutable.value=mutable.value.copy(phase="Speaking",level=(peak/32768f).coerceIn(0f,1f))
                var offset=0
                while(offset<frame.size && !closed.get() && !flushAudio.get()){
                    val n=out.write(frame,offset,frame.size-offset,AudioTrack.WRITE_BLOCKING)
                    if(n<=0)throw IllegalStateException("Voice playback interrupted")
                    offset+=n
                }
            }
        }catch(_:Exception){if(!closed.get())stop("Audio output unavailable")}
        finally{
            synchronized(audioLock){
                if(player===track)player=null
                runCatching{track?.pause()}
                runCatching{track?.flush()}
                runCatching{track?.release()}
            }
        }
    }

    /** Drop camera frames instead of accumulating images when the connection is busy. */
    fun sendImage(jpeg:ByteArray):Boolean=synchronized(wsLock){
        val socket=ws ?: return@synchronized false
        val now=SystemClock.elapsedRealtime()
        if(closed.get() || !started.get() || jpeg.size !in 4..96*1024 ||
            now-lastImageAt<2000L || socket.queueSize()>8*1024L)return@synchronized false
        if(jpeg[0]!=0xff.toByte() || jpeg[1]!=0xd8.toByte())return@synchronized false
        val event=JSONObject().put("type","image").put("mime_type","image/jpeg")
            .put("data",Base64.encodeToString(jpeg,Base64.NO_WRAP))
        val accepted=socket.send(event.toString())
        if(accepted)lastImageAt=now
        accepted
    }

    fun sendCameraQuestion():Boolean=synchronized(wsLock){
        val socket=ws ?: return@synchronized false
        if(closed.get() || !started.get() || mutable.value.cameraFrames==0 || socket.queueSize()>8*1024L)return@synchronized false
        socket.send(JSONObject().put("type","camera_question")
            .put("text","Briefly describe what is visible in the latest camera frame.").toString())
    }

    fun stop(reason:String="Call ended"){
        if(!closed.compareAndSet(false,true))return
        synchronized(wsLock){ws?.cancel();ws=null}
        output.clear()
        synchronized(audioLock){
            runCatching{recorder?.stop()}
            runCatching{player?.pause()}
            runCatching{player?.flush()}
            speakerRoute?.close()
            speakerRoute=null
        }
        mutable.value=mutable.value.copy(phase=reason,level=0f)
    }
}
