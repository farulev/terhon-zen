package com.phoneuse.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/** User-enabled first-party STT. Recording is foreground-only, held in memory and never automatically retried. */
object WhisperVoice {
    const val RATE = 16000
    const val MAX_SECONDS = 30



    class Failure(val reason:VoiceError): IOException(reason.name)
    fun language(tag:String):String=tag.substringBefore('-').lowercase().takeIf{it in setOf("en","ru","ko","zh")} ?: "auto"
    fun wav(pcm:ByteArray):ByteArray {
        require(pcm.size % 2 == 0 && pcm.size <= RATE*2*MAX_SECONDS)
        return ByteBuffer.allocate(44+pcm.size).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII));putInt(36+pcm.size)
            put("WAVEfmt ".toByteArray(Charsets.US_ASCII));putInt(16)
            putShort(1);putShort(1);putInt(RATE);putInt(RATE*2);putShort(2);putShort(16)
            put("data".toByteArray(Charsets.US_ASCII));putInt(pcm.size);put(pcm)
        }.array()
    }
    @SuppressLint("MissingPermission")
    suspend fun record(stop:AtomicBoolean,onReady:()->Unit):ByteArray=withContext(Dispatchers.IO){
        val min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
        if(min<=0)throw Failure(VoiceError.AUDIO)
        val audio=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,RATE,
            AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(min,6400))
        val pcm=ByteArrayOutputStream()
        val samples=ShortArray(1600)
        var peak=0
        try{
            if(audio.state!=AudioRecord.STATE_INITIALIZED)throw Failure(VoiceError.AUDIO)
            audio.startRecording()
            if(audio.recordingState!=AudioRecord.RECORDSTATE_RECORDING)throw Failure(VoiceError.AUDIO)
            onReady()
            val until=SystemClock.elapsedRealtime()+MAX_SECONDS*1000L
            while(!stop.get() && SystemClock.elapsedRealtime()<until && pcm.size()<RATE*2*MAX_SECONDS){
                ensureActive()
                val remaining=(RATE*2*MAX_SECONDS-pcm.size())/2
                val count=audio.read(samples,0,minOf(samples.size,remaining),AudioRecord.READ_NON_BLOCKING)
                if(count<0)throw Failure(VoiceError.AUDIO)
                if(count==0){delay(15);continue}
                for(i in 0 until count){
                    val v=samples[i].toInt()
                    peak=maxOf(peak,abs(v))
                    pcm.write(v and 255);pcm.write((v shr 8) and 255)
                }
            }
            ensureActive()
            if(pcm.size()<RATE || peak<64)throw Failure(VoiceError.NO_MATCH)
            wav(pcm.toByteArray())
        } finally {
            samples.fill(0)
            runCatching { audio.stop() }
            audio.release()
            pcm.reset()
        }
    }
    fun statusError(code:Int):VoiceError=when(code){
        401,403->VoiceError.WHISPER_ACCOUNT
        402->VoiceError.WHISPER_CREDITS
        422->VoiceError.NO_MATCH
        429->VoiceError.BUSY
        404->VoiceError.UNAVAILABLE
        else->VoiceError.NETWORK
    }
}
