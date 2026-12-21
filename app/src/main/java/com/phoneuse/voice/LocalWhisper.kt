package com.phoneuse.voice

import android.content.Context
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperConfig
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest

/** Local-only multilingual STT. No credentials, network request, or Android recognizer. */
object LocalWhisper {
    const val MODEL = "ggml-base.bin"
    const val SIZE = 147951465L
    const val SHA256 = "60ed5bc3dd14eea856493d334349b405782ddcaf0028d4b5df4088345fba2efe"
    private val lock = Mutex()
    private var verified: Pair<Long,Long>? = null

    private suspend fun digest(file:File):String {
        val hash=MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val bytes=ByteArray(128*1024)
            while(true) {
                currentCoroutineContext().ensureActive()
                val count=input.read(bytes)
                if(count<0)break
                hash.update(bytes,0,count)
            }
        }
        return hash.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    private suspend fun prepare(context:Context):File {
        val dir=File(context.noBackupFilesDir,"whisper").apply { mkdirs() }
        val model=File(dir,MODEL)
        val stamp=model.length() to model.lastModified()
        if(model.isFile && model.length()==SIZE &&
            (verified==stamp || digest(model)==SHA256)) {
            verified=stamp
            return model
        }
        val temp=File(dir,"$MODEL.part")
        try {
            check(dir.usableSpace > SIZE+16*1024*1024)
            context.assets.open("whisper/$MODEL").use { input ->
                temp.outputStream().buffered().use { out ->
                    val bytes=ByteArray(128*1024)
                    while(true) {
                        currentCoroutineContext().ensureActive()
                        val count=input.read(bytes)
                        if(count<0)break
                        out.write(bytes,0,count)
                    }
                }
            }
            check(temp.length()==SIZE && digest(temp)==SHA256)
            check(temp.renameTo(model))
            verified=model.length() to model.lastModified()
            return model
        } finally { temp.delete() }
    }

    suspend fun transcribe(context:Context,wav:ByteArray):String = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureActive()
            require(wav.size in 32044..960044)
            val modelFile=try { prepare(context.applicationContext) }
            catch(e:CancellationException){throw e}
            catch(_:Exception){throw WhisperVoice.Failure(VoiceError.LOCAL_MODEL)}
            val audio=File.createTempFile("whisper-", ".wav", context.cacheDir)
            try {
                audio.writeBytes(wav)
                ensureActive()
                // Native inference cannot reliably be interrupted. Serialize calls and always release
                // the model; the caller checks cancellation before exposing any transcription.
                val text=withContext(NonCancellable) {
                    val model=Whisper.loadModel(context.applicationContext,modelFile.absolutePath)
                    try {
                        Whisper.transcribe(model,audio.absolutePath,
                            WhisperConfig(language="auto",translate=false,threads=2)).text.trim()
                    } finally { Whisper.releaseModel(model) }
                }
                ensureActive()
                if(text.isBlank() || text.length>4000) throw WhisperVoice.Failure(VoiceError.NO_MATCH)
                text
            } catch(e:CancellationException){throw e}
            catch(e:WhisperVoice.Failure){throw e}
            catch(_:LinkageError){throw WhisperVoice.Failure(VoiceError.LOCAL_ENGINE)}
            catch(_:Exception){throw WhisperVoice.Failure(VoiceError.LOCAL_ENGINE)}
            finally { audio.delete() }
        }
    }
}
