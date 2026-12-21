package com.phoneuse.organism

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest

/** Pinned first-party model catalogue. Android owns the resumable transfer. */
object OfflineModels {
    private const val NAME = "Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
    private const val SIZE = 546660344L
    private const val SHA = "e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2"
    private const val URL = "https://terhon.com/models/$NAME"
    private val lock = Mutex()
    data class Status(val ready: Boolean = false, val active: Boolean = false, val message: String = "Not downloaded")
    private fun prefs(c: Context) = c.getSharedPreferences("terhon_offline", Context.MODE_PRIVATE)
    private fun internalModel(c:Context)=File(File(c.filesDir,"offline-model"),NAME)
    private fun externalModel(c:Context)=File(c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: error("Storage unavailable"),NAME)
    private fun modelFile(c: Context):File {
        val internal=internalModel(c)
        return if(internal.isFile&&internal.length()==SIZE&&prefs(c).getString("verified_path",null)==internal.absolutePath)internal else externalModel(c)
    }
    private fun manager(c: Context) = c.getSystemService(DownloadManager::class.java)
    fun ready(c: Context): Boolean = runCatching {
        val f = modelFile(c)
        f.isFile && f.canRead() && f.length() == SIZE && prefs(c).getLong("verified", -1) == f.lastModified()
    }.getOrDefault(false)
    /** Accept an owner-provided copy only after matching the pinned model digest. */
    suspend fun importStaged(c: Context): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val internal=internalModel(c)
            val internalStaged=File(internal.parentFile,NAME+".import")
            val f=if(internalStaged.isFile && internalStaged.length()==SIZE)internal else externalModel(c)
            val staged=File(f.parentFile,NAME+".import")
            if(!staged.isFile || staged.length()!=SIZE || digest(staged)!=SHA)return@withLock false
            if(ready(c) && modelFile(c)==f){staged.delete();return@withLock true}
            val old=File(f.parentFile,NAME+".previous")
            if(f.exists()){check(!old.exists() || old.delete());check(f.renameTo(old))}
            if(!staged.renameTo(f)){if(old.exists())old.renameTo(f);error("Model replacement failed")}
            check(prefs(c).edit().remove("download").putLong("verified",f.lastModified()).putString("verified_path",f.absolutePath).commit())
            // Old invalid copy retained for diagnosis. No active DownloadManager transfer is started.
            true
        }
    }
    fun internetAvailable(c:Context):Boolean = runCatching {
        val cm=c.getSystemService(android.net.ConnectivityManager::class.java)
        cm?.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true
    }.getOrDefault(false)
    // Keep a paired private server eligible even when Android has no public internet (USB).
    fun preferOffline(c: Context) = prefs(c).getBoolean("offline",false) || !internetAvailable(c)
    fun setOffline(c: Context, value: Boolean) { prefs(c).edit().putBoolean("offline", value).apply() }
    suspend fun status(c: Context): Status = withContext(Dispatchers.IO) {
        lock.withLock {
            if (ready(c)) return@withLock Status(true, false, "Offline model ready")
            val id = prefs(c).getLong("download", -1)
            if (id < 0) return@withLock Status()
            val m = manager(c)
            m.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
                if (!cursor.moveToFirst()) return@withLock Status(message = "Download missing. Retry.")
                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val bytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val f = modelFile(c)
                        val valid = f.isFile && f.length() == SIZE && digest(f) == SHA
                        if (!valid) {
                            m.remove(id)
                            prefs(c).edit().remove("download").remove("verified").apply()
                            f.delete()
                            return@withLock Status(message = "Checksum failed. Retry download.")
                        }
                        prefs(c).edit().putLong("verified", f.lastModified()).putString("verified_path",f.absolutePath).apply()
                        return@withLock Status(true, false, "Offline model ready")
                    }
                    DownloadManager.STATUS_FAILED -> return@withLock Status(message = "Download failed. Retry.")
                    else -> return@withLock Status(active = true, message = "Downloaded ${(bytes.coerceAtLeast(0) * 100 / SIZE).coerceIn(0,100)}%")
                }
            }
            Status(message = "Download unavailable. Retry.")
        }
    }
    suspend fun download(c: Context, allowMobileData: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (ready(c)) return@withLock
            val f = modelFile(c)
            val m = manager(c)
            val old = prefs(c).getLong("download", -1)
            if (old >= 0) {
                val active = m.query(DownloadManager.Query().setFilterById(old))?.use {
                    it.moveToFirst() && it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) in
                        listOf(DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED, DownloadManager.STATUS_SUCCESSFUL)
                } == true
                if (active) return@withLock
                m.remove(old)
            }
            if (f.exists()) check(f.delete())
            check((f.parentFile?.usableSpace ?: 0L) >= SIZE + 300_000_000L) { "Insufficient free space" }
            val request = DownloadManager.Request(Uri.parse(URL)).setTitle("Terhon offline model")
                .setDescription("Qwen2.5 0.5B Q8 (547 MB)")
                .setAllowedOverMetered(allowMobileData).setAllowedOverRoaming(false)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(c, Environment.DIRECTORY_DOWNLOADS, NAME)
            val id = m.enqueue(request)
            prefs(c).edit().putLong("download", id).remove("verified").apply()
        }
    }
    suspend fun cancel(c: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!ready(c)) {
                val id = prefs(c).getLong("download", -1)
                if (id >= 0) manager(c).remove(id)
                prefs(c).edit().remove("download").remove("verified").apply()
            }
        }
    }
    private fun digest(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buf = ByteArray(1024 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    suspend fun ask(c: Context, prompt: String): String = withContext(Dispatchers.Default) {
        lock.withLock {
            check(ready(c)) { "Download and verify the offline model first." }
            check(prompt.length <= 1600) { "Offline model: shorten the message." }
            val options = LlmInference.LlmInferenceOptions.builder().setModelPath(modelFile(c).absolutePath)
                .setMaxTokens(1024).build()
            LlmInference.createFromOptions(c.applicationContext, options).use { engine ->
                engine.generateResponse(prompt).trim().also { check(it.isNotBlank()) { "Empty local answer." } }
            }
        }
    }
}
