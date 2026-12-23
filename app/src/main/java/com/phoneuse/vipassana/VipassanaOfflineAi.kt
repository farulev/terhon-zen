package com.phoneuse.vipassana

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * 100% Offline Vipassana & Meditation AI engine.
 * - Extracts the bundled Qwen2.5-0.5B-Instruct MediaPipe .task model from APK assets once.
 * - Automatically selects context/token budget & memory profile based on phone RAM.
 * - Grounds every answer in an embedded Russian & English Vipassana / neuroscience knowledge base.
 * - Never fails: falls back seamlessly to the curated offline Vipassana guide if unpacking or low-RAM.
 */
object VipassanaOfflineAi {
    private const val TAG = "VipassanaOfflineAi"
    private const val ASSET_MODEL = "models/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
    private const val MODEL_NAME = "Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
    const val EXPECTED_BYTES = 546660344L
    const val MODEL_DOWNLOAD_URL =
        "https://github.com/farulev/terhon-zen/releases/download/v1.0.9/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
    const val MODEL_SHA256 =
        "e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2"
    val isLiteBuild: Boolean
        get() = !com.phoneuse.BuildConfig.BUNDLED_OFFLINE_MODEL

    enum class RamTier(val labelEn: String, val labelRu: String, val maxTokens: Int, val historyTurns: Int, val kbSnippets: Int) {
        LITE("Lite (<4 GB RAM)", "Лайт (<4 ГБ ОЗУ)", 512, 1, 1),
        BALANCED("Balanced (4-7 GB RAM)", "Баланс (4-7 ГБ ОЗУ)", 896, 2, 1),
        FULL("Full (8+ GB RAM)", "Полный (8+ ГБ ОЗУ)", 1280, 3, 2),
    }

    data class DeviceProfile(
        val totalRamGb: Double,
        val availRamGb: Double,
        val lowMemory: Boolean,
        val tier: RamTier,
    ) {
        fun badge(ru: Boolean): String {
            val gb = String.format("%.1f", totalRamGb)
            return if (ru) "Локальный ИИ · Qwen 2.5 · " + gb + " ГБ (" + tier.labelRu + ")"
            else "Offline AI · Qwen 2.5 · " + gb + " GB (" + tier.labelEn + ")"
        }
    }

    data class EngineState(
        val ready: Boolean = false,
        val unpacking: Boolean = false,
        val downloading: Boolean = false,
        val needsDownload: Boolean = false,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = EXPECTED_BYTES,
        val progressPercent: Int = 0,
        val errorEn: String? = null,
        val errorRu: String? = null,
        val statusEn: String = "Preparing offline model...",
        val statusRu: String = "Подготовка оффлайн-модели...",
    )

    data class ChatTurn(val user: Boolean, val text: String)

    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state

    private val unpackMutex = Mutex()
    private val inferMutex = Mutex()
    @Volatile private var cachedEngine: LlmInference? = null
    @Volatile private var cachedMaxTokens: Int = 0
    @Volatile private var cancelDownloadFlag: Boolean = false

    fun detectProfile(context: Context): DeviceProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val totalGb = if (info.totalMem > 0L) info.totalMem / 1_073_741_824.0 else 4.0
        val availGb = if (info.availMem > 0L) info.availMem / 1_073_741_824.0 else 1.5
        val tier = when {
            info.lowMemory || totalGb < 3.8 || availGb < 1.1 -> RamTier.LITE
            totalGb < 7.3 -> RamTier.BALANCED
            else -> RamTier.FULL
        }
        return DeviceProfile(totalGb, availGb, info.lowMemory, tier)
    }

    private fun modelFile(context: Context): File = File(File(context.filesDir, "offline-model"), MODEL_NAME)
    private fun partFile(context: Context): File = File(File(context.filesDir, "offline-model"), "$MODEL_NAME.part")

    fun cancelDownload() {
        cancelDownloadFlag = true
    }

    suspend fun ensureReady(context: Context): Boolean = withContext(Dispatchers.IO) {
        unpackMutex.withLock {
            val out = modelFile(context)
            if (out.isFile && out.length() == EXPECTED_BYTES) {
                _state.value = EngineState(
                    ready = true,
                    needsDownload = false,
                    downloadedBytes = EXPECTED_BYTES,
                    progressPercent = 100,
                    statusEn = "Offline AI ready",
                    statusRu = "Оффлайн-ИИ готов",
                )
                return@withLock true
            }
            if (isLiteBuild) {
                val existing = partFile(context).let { if (it.isFile) it.length().coerceIn(0L, EXPECTED_BYTES) else 0L }
                val pct = ((existing * 100L) / EXPECTED_BYTES).toInt().coerceIn(0, 99)
                _state.value = EngineState(
                    ready = false,
                    needsDownload = true,
                    downloadedBytes = existing,
                    progressPercent = pct,
                    statusEn = "Download Offline AI model (521 MB)",
                    statusRu = "Скачайте модель оффлайн-ИИ (521 МБ)",
                )
                return@withLock false
            }
            _state.value = EngineState(ready = false, unpacking = true, progressPercent = 1, statusEn = "Unpacking offline AI...", statusRu = "Распаковка оффлайн-ИИ...")
            try {
                out.parentFile?.mkdirs()
                val tmp = File(out.parentFile, MODEL_NAME + ".tmp")
                if (tmp.exists()) tmp.delete()
                context.assets.open(ASSET_MODEL).use { input ->
                    tmp.outputStream().buffered(1024 * 1024).use { output ->
                        val buf = ByteArray(1024 * 1024)
                        var copied = 0L
                        var lastPct = 0
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            copied += n
                            val pct = ((copied * 100L) / EXPECTED_BYTES).toInt().coerceIn(1, 99)
                            if (pct != lastPct) {
                                lastPct = pct
                                _state.value = EngineState(
                                    ready = false,
                                    unpacking = true,
                                    progressPercent = pct,
                                    statusEn = "Preparing offline AI (" + pct + "%)",
                                    statusRu = "Подготовка оффлайн-ИИ (" + pct + "%)",
                                )
                            }
                        }
                    }
                }
                if (out.exists()) out.delete()
                check(tmp.renameTo(out)) { "Failed to finalize model file" }
                _state.value = EngineState(ready = true, progressPercent = 100, statusEn = "Offline AI ready", statusRu = "Оффлайн-ИИ готов")
                true
            } catch (e: Throwable) {
                Log.w(TAG, "Bundled model unpack failed, using built-in Vipassana KB fallback", e)
                _state.value = EngineState(ready = false, unpacking = false, statusEn = "Vipassana Guide (Lite)", statusRu = "Гид випассаны (Лайт)")
                false
            }
        }
    }

    suspend fun downloadModel(context: Context): Boolean = withContext(Dispatchers.IO) {
        cancelDownloadFlag = false
        unpackMutex.withLock {
            val out = modelFile(context)
            if (out.isFile && out.length() == EXPECTED_BYTES) {
                _state.value = EngineState(
                    ready = true,
                    needsDownload = false,
                    downloadedBytes = EXPECTED_BYTES,
                    progressPercent = 100,
                    statusEn = "Offline AI ready",
                    statusRu = "Оффлайн-ИИ готов",
                )
                return@withLock true
            }
            val dir = out.parentFile ?: context.filesDir
            dir.mkdirs()
            val part = partFile(context)
            var existing = if (part.isFile) part.length() else 0L
            if (existing > EXPECTED_BYTES) {
                part.delete()
                existing = 0L
            }
            val remaining = EXPECTED_BYTES - existing
            if (dir.usableSpace < remaining + 48L * 1024L * 1024L) {
                _state.value = EngineState(
                    ready = false,
                    needsDownload = true,
                    downloadedBytes = existing,
                    progressPercent = ((existing * 100L) / EXPECTED_BYTES).toInt().coerceIn(0, 99),
                    errorEn = "Not enough storage space (~570 MB required).",
                    errorRu = "Недостаточно свободной памяти (нужно ~570 МБ).",
                    statusEn = "Insufficient storage",
                    statusRu = "Недостаточно памяти",
                )
                return@withLock false
            }

            _state.value = EngineState(
                ready = false,
                downloading = true,
                needsDownload = true,
                downloadedBytes = existing,
                progressPercent = ((existing * 100L) / EXPECTED_BYTES).toInt().coerceIn(0, 99),
                statusEn = "Connecting...",
                statusRu = "Подключение...",
            )

            var conn: HttpURLConnection? = null
            try {
                if (existing < EXPECTED_BYTES) {
                    conn = openFollowingRedirects(MODEL_DOWNLOAD_URL, existing)
                    val code = conn.responseCode
                    val append = (code == HttpURLConnection.HTTP_PARTIAL && existing > 0L)
                    if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                        throw IllegalStateException("HTTP " + code)
                    }
                    if (!append) {
                        existing = 0L
                    }
                    var downloaded = existing
                    var lastReportedBytes = downloaded
                    conn.inputStream.buffered(128 * 1024).use { input ->
                        FileOutputStream(part, append).buffered(128 * 1024).use { output ->
                            val buf = ByteArray(128 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                if (cancelDownloadFlag) {
                                    throw CancellationException("Download cancelled by user")
                                }
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                                downloaded += n
                                if (downloaded - lastReportedBytes >= 512 * 1024 || downloaded >= EXPECTED_BYTES) {
                                    lastReportedBytes = downloaded
                                    val pct = ((downloaded * 100L) / EXPECTED_BYTES).toInt().coerceIn(0, 99)
                                    val mbDone = downloaded / (1024 * 1024)
                                    val mbTotal = EXPECTED_BYTES / (1024 * 1024)
                                    _state.value = EngineState(
                                        ready = false,
                                        downloading = true,
                                        needsDownload = true,
                                        downloadedBytes = downloaded,
                                        progressPercent = pct,
                                        statusEn = "Downloading AI: " + mbDone + " / " + mbTotal + " MB (" + pct + "%)",
                                        statusRu = "Загрузка ИИ: " + mbDone + " / " + mbTotal + " МБ (" + pct + "%)",
                                    )
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (part.length() != EXPECTED_BYTES) {
                    throw IllegalStateException("Incomplete download: " + part.length() + " / " + EXPECTED_BYTES)
                }

                _state.value = EngineState(
                    ready = false,
                    downloading = true,
                    needsDownload = true,
                    downloadedBytes = EXPECTED_BYTES,
                    progressPercent = 99,
                    statusEn = "Verifying SHA-256...",
                    statusRu = "Проверка SHA-256...",
                )
                val sha = computeSha256(part)
                if (!sha.equals(MODEL_SHA256, ignoreCase = true)) {
                    part.delete()
                    throw IllegalStateException("Checksum mismatch")
                }

                if (out.exists()) out.delete()
                check(part.renameTo(out)) { "Failed to finalize downloaded model" }
                _state.value = EngineState(
                    ready = true,
                    downloading = false,
                    needsDownload = false,
                    downloadedBytes = EXPECTED_BYTES,
                    progressPercent = 100,
                    statusEn = "Offline AI ready",
                    statusRu = "Оффлайн-ИИ готов",
                )
                true
            } catch (e: CancellationException) {
                val cur = if (part.isFile) part.length().coerceIn(0L, EXPECTED_BYTES) else 0L
                val pct = ((cur * 100L) / EXPECTED_BYTES).toInt().coerceIn(0, 99)
                _state.value = EngineState(
                    ready = false,
                    downloading = false,
                    needsDownload = true,
                    downloadedBytes = cur,
                    progressPercent = pct,
                    statusEn = "Download paused (" + pct + "%)",
                    statusRu = "Загрузка приостановлена (" + pct + "%)",
                )
                if (!cancelDownloadFlag) throw e
                false
            } catch (e: Throwable) {
                Log.w(TAG, "Offline AI model download failed", e)
                val cur = if (part.isFile) part.length().coerceIn(0L, EXPECTED_BYTES) else 0L
                val pct = ((cur * 100L) / EXPECTED_BYTES).toInt().coerceIn(0, 99)
                _state.value = EngineState(
                    ready = false,
                    downloading = false,
                    needsDownload = true,
                    downloadedBytes = cur,
                    progressPercent = pct,
                    errorEn = "Download interrupted (" + (e.message ?: "network error") + "). Tap Retry to resume.",
                    errorRu = "Ошибка загрузки (" + (e.message ?: "сеть") + "). Нажмите «Повторить» для докачки.",
                    statusEn = "Download failed",
                    statusRu = "Ошибка загрузки",
                )
                false
            } finally {
                runCatching { conn?.disconnect() }
            }
        }
    }

    private fun openFollowingRedirects(startUrl: String, rangeStart: Long): HttpURLConnection {
        var urlStr = startUrl
        repeat(8) {
            val c = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "TerhonZen/1.0.18")
                if (rangeStart > 0L) {
                    setRequestProperty("Range", "bytes=" + rangeStart + "-")
                }
            }
            val code = c.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect without Location")
                urlStr = URL(URL(urlStr), loc).toString()
            } else {
                return c
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private suspend fun computeSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(256 * 1024).use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                if (cancelDownloadFlag) throw CancellationException("Cancelled during verification")
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun releaseEngine() {
        runCatching { cachedEngine?.close() }
        cachedEngine = null
        cachedMaxTokens = 0
    }

    suspend fun ask(
        context: Context,
        userMessage: String,
        history: List<ChatTurn>,
        companionMode: String = "brain",
    ): String = withContext(Dispatchers.Default) {
        val ru = isRussian(userMessage)
        val profile = detectProfile(context)
        val kbHits = VipassanaKnowledgeBase.search(userMessage, profile.tier.kbSnippets)

        // Isolate pure short greetings so a small on-device model never produces broken grammar or hallucinations.
        if (kbHits.isEmpty() && VipassanaKnowledgeBase.isSimpleGreeting(userMessage)) {
            return@withContext VipassanaKnowledgeBase.greetingReply(ru)
        }

        val fileReady = modelFile(context).let { it.isFile && it.length() == EXPECTED_BYTES }
        if (!fileReady) {
            return@withContext VipassanaKnowledgeBase.directKbReply(
                query = userMessage,
                ru = ru,
                hits = kbHits,
                unpacking = _state.value.unpacking,
            )
        }

        inferMutex.withLock {
            try {
                val engine = getOrCreateEngine(context.applicationContext, profile.tier.maxTokens)
                val prompt = buildQwenPrompt(userMessage, history.takeLast(profile.tier.historyTurns * 2), kbHits, ru, companionMode)
                val sessionOpts = LlmInferenceSession.LlmInferenceSessionOptions.builder()
                    .setTemperature(0.42f)
                    .setTopP(0.85f)
                    .setTopK(32)
                    .build()
                val raw = LlmInferenceSession.createFromOptions(engine, sessionOpts).use { session ->
                    session.addQueryChunk(prompt)
                    session.generateResponse().trim()
                }
                val cleaned = cleanResponse(raw)
                if (cleaned.length >= 12) cleaned
                else VipassanaKnowledgeBase.directKbReply(userMessage, ru, kbHits, unpacking = false)
            } catch (e: Throwable) {
                Log.w(TAG, "Local LLM inference fallback", e)
                releaseEngine()
                VipassanaKnowledgeBase.directKbReply(userMessage, ru, kbHits, unpacking = false)
            }
        }
    }

    private fun getOrCreateEngine(appContext: Context, maxTokens: Int): LlmInference {
        val existing = cachedEngine
        if (existing != null && cachedMaxTokens == maxTokens) return existing
        releaseEngine()
        val opts = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(modelFile(appContext).absolutePath)
            .setMaxTokens(maxTokens)
            .build()
        return LlmInference.createFromOptions(appContext, opts).also {
            cachedEngine = it
            cachedMaxTokens = maxTokens
        }
    }

    private fun buildQwenPrompt(
        userMessage: String,
        recent: List<ChatTurn>,
        kbHits: List<VipassanaKnowledgeBase.KbEntry>,
        ru: Boolean,
        companionMode: String,
    ): String {
        val sys = VipassanaKnowledgeBase.buildSystemPrompt(ru, kbHits, companionMode)
        return buildString {
            append("<|im_start|>system\n").append(sys).append("<|im_end|>\n")
            for (turn in recent) {
                val role = if (turn.user) "user" else "assistant"
                append("<|im_start|>").append(role).append("\n").append(turn.text.take(240)).append("<|im_end|>\n")
            }
            append("<|im_start|>user\n").append(userMessage.take(500)).append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
        }
    }

    private fun cleanResponse(raw: String): String {
        var s = raw
            .replace("<|im_end|>", "")
            .replace("<|endoftext|>", "")
            .replace("<|im_start|>assistant", "")
            .replace("\\n", "\n")
            .replace("\\r", "")
            .replace("\r", "")
            .trim()
        // Strip any stray leading literal "n\" or "\n"
        while (s.startsWith("\\n") || s.startsWith("n\\")) {
            s = s.substring(2).trimStart()
        }
        // Collapse 3+ consecutive newlines
        s = s.replace(Regex("\n{3,}"), "\n\n").trim()
        // Trim mid-sentence cutoff if the model hit maxTokens without terminal punctuation
        if (s.length > 80 && s.last() !in charArrayOf('.', '!', '?', ':', ')', '»', '"', '…')) {
            val lastEnd = maxOf(s.lastIndexOf('.'), s.lastIndexOf('!'), s.lastIndexOf('?'))
            if (lastEnd >= s.length * 0.45) {
                s = s.substring(0, lastEnd + 1).trimEnd()
            }
        }
        return s
    }

    private fun isRussian(text: String): Boolean {
        val cyr = text.count { it in 'Ѐ'..'ӿ' }
        if (cyr > 0) return true
        return com.phoneuse.i18n.Lang.tag == "ru" && text.none { it in 'a'..'z' || it in 'A'..'Z' }
    }
}
