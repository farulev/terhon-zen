package com.phoneuse.router

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.phoneuse.app.AppGraph
import com.phoneuse.chat.ChatRepository
import com.phoneuse.chat.MessageRole
import com.phoneuse.notify.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** A scheduled item as listed by a router. */
data class SItem(val base: String, val id: String, val text: String, val kind: String, val at: Long, val status: String,
                 val taskId: String?, val result: String, val device: String)

/** The chat side of the Terhon intent router: submit, stream into bubbles, confirm, schedule, deliver fired items. */
object RouterHub {
    private const val TAG = "TerhonRouter"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val streaming = ConcurrentHashMap.newKeySet<String>()

    private fun client(c: Context, base: String) = RouterClient(base, RouterStore.token(c))
    fun stripPrefix(t: String) = t.trim().replace(Regex("^(Chat|Task|Чат|Задача):\\s*", RegexOption.IGNORE_CASE), "")

    /** True when some router answers its health check. Blocking network: runs on IO. */
    suspend fun reachable(): Boolean = withContext(Dispatchers.IO) { RouterEndpoints.pick() != null }

    /** Submits [text]; returns (base, task id) or null when neither router takes it (the caller falls back to the old chat). */
    suspend fun submit(c: Context, text: String): Pair<String, String>? = withContext(Dispatchers.IO) {
        RouterEndpoints.token = RouterStore.token(c)
        for (attempt in 0..1) {
            val base = RouterEndpoints.pick(fresh = attempt > 0) ?: return@withContext null
            try { return@withContext base to client(c, base).submit(text) }
            catch (e: RouterHttpException) { Log.w(TAG, "submit http " + e.code); if (e.code == 401 && (base == RouterEndpoints.VPS || base == RouterEndpoints.HTTPS)) { RouterEndpoints.forget(); continue } else return@withContext null }
            catch (e: Exception) { Log.w(TAG, "submit " + e.javaClass.simpleName); RouterEndpoints.forget() }
        }
        null
    }

    fun start(c: Context, t: RTask) { RouterStore.put(c, t); follow(c, t.id) }

    /** Streams one task's events into its bubble until it ends or waits for the user; long PC jobs keep polling. */
    fun follow(c: Context, id: String) {
        val app = c.applicationContext
        if (!streaming.add(id)) return
        scope.launch {
            var backoff = 3_000L
            try {
                while (true) {
                    val t = RouterStore.task(id) ?: return@launch
                    if (t.terminal || t.status == "needs_confirmation" || t.status == "needs_input") break
                    try {
                        val last = client(app, t.base).stream(id, t.seq) { ev, seq -> apply(app, id, ev, seq) }
                        RouterStore.update(app, id) { it.copy(seq = maxOf(it.seq, last)) }
                        backoff = 3_000L
                        val now = RouterStore.task(id) ?: return@launch
                        if (now.status == "waiting_for_pc" || now.status == "routing" || now.status == "running" || now.status == "confirmed") delay(15_000)
                    } catch (e: RouterHttpException) {
                        if (e.code == 404) {
                            RouterStore.update(app, id) { it.copy(status = if (it.answer.isNotBlank()) "done" else "lost",
                                answer = it.answer.ifBlank { "Роутер перезапустился и потерял эту задачу. Отправьте её ещё раз." }) }
                            break
                        }
                        delay(backoff); backoff = minOf(backoff * 2, 60_000L)
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { delay(backoff); backoff = minOf(backoff * 2, 60_000L) }
                }
            } finally {
                streaming.remove(id)
                // A plain-language schedule ("через час ..."): its result comes back to this same chat.
                RouterStore.task(id)?.takeIf { it.capability == "schedule" && it.status == "done" && !it.scheduled }?.let { t ->
                    runCatching {
                        val sch = client(app, t.base).task(id).optJSONObject("result")?.optJSONObject("schedule")
                        if (sch != null) { RouterStore.setOrigin(app, sch.getString("id"), t.cid); wakeAt(app, sch.getString("id"), sch.getLong("at") * 1000) }
                    }
                }
                notifyIfDone(app, id)
            }
        }
    }

    private fun apply(c: Context, id: String, ev: RouterEvent, seq: Int) {
        RouterStore.update(c, id) { t ->
            val s = t.copy(seq = maxOf(t.seq, seq))
            when (ev) {
                is RouterEvent.Routed -> s.copy(capability = ev.capability, title = ev.title, where = ev.where)
                is RouterEvent.Progress -> s.copy(progress = ev.text)
                is RouterEvent.Running -> s.copy(status = "running", where = ev.where.ifBlank { s.where })
                is RouterEvent.NeedsConfirmation -> s.copy(status = "needs_confirmation", summary = ev.summary)
                is RouterEvent.NeedsInput -> s.copy(status = "needs_input")
                is RouterEvent.WaitingForPc -> s.copy(status = "waiting_for_pc", progress = ev.text)
                is RouterEvent.Result -> s.copy(answer = ev.answer)
                is RouterEvent.Failed -> s.copy(status = "failed", answer = s.answer.ifBlank { "Не получилось: " + ev.error.take(300) })
                is RouterEvent.Finished -> s.copy(status = ev.status)
            }
        }
    }

    private fun notifyIfDone(c: Context, id: String) {
        val t = RouterStore.task(id) ?: return
        if (t.notified || !(t.terminal || t.status == "needs_confirmation")) return
        if (!t.scheduled && AppGraph.uiVisible.value) return
        val body = when (t.status) { "needs_confirmation" -> "Нужно подтверждение: " + t.summary; else -> t.answer.ifBlank { t.status } }
        val title = if (t.scheduled) "Terhon, расписание" else "Terhon"
        runCatching { Notifier.result(c, t.cid, title, body, quiet = false, tag = "terhon_router", id = id.hashCode()) }
        RouterStore.update(c, id) { it.copy(notified = true) }
    }

    fun confirm(c: Context, id: String, approve: Boolean) {
        val app = c.applicationContext
        val t = RouterStore.task(id) ?: return
        RouterStore.update(app, id) { it.copy(status = if (approve) "confirmed" else "rejected", answer = if (approve) it.answer else "Отменено, ничего не выполнено.") }
        scope.launch {
            try { client(app, t.base).confirm(id, approve); if (approve) follow(app, id) }
            catch (e: Exception) { RouterStore.update(app, id) { it.copy(status = "needs_confirmation", progress = "Роутер не ответил, попробуйте ещё раз") } }
        }
    }

    fun answer(c: Context, id: String, text: String) {
        val app = c.applicationContext
        val t = RouterStore.task(id) ?: return
        RouterStore.update(app, id) { it.copy(status = "routing", answer = "") }
        scope.launch {
            try { client(app, t.base).answer(id, text); follow(app, id) }
            catch (e: Exception) { RouterStore.update(app, id) { it.copy(status = "needs_input") } }
        }
    }

    /** Re-attaches to tasks that were still running when the app was closed. */
    fun resumeAll(c: Context) { for (t in RouterStore.unfinished(c)) follow(c, t.id) }

    // ---------------- scheduling ----------------
    suspend fun schedule(c: Context, text: String, atMillis: Long?, cid: Long?): JSONObject? = withContext(Dispatchers.IO) {
        RouterEndpoints.token = RouterStore.token(c)
        val base = RouterEndpoints.pick() ?: RouterEndpoints.pick(fresh = true) ?: return@withContext null
        try {
            val it = client(c, base).schedule(text, atMillis?.let { it / 1000 })
            if (cid != null) RouterStore.setOrigin(c, it.getString("id"), cid)
            wakeAt(c, it.getString("id"), it.getLong("at") * 1000)
            it.put("base", base)
        } catch (e: Exception) { Log.w(TAG, "schedule " + e.javaClass.simpleName); null }
    }

    suspend fun list(c: Context): List<SItem> = withContext(Dispatchers.IO) {
        val out = LinkedHashMap<String, SItem>()
        RouterEndpoints.token = RouterStore.token(c)
        // HTTPS and Tailscale-VPS are the same router: list it once (HTTPS when it answers).
        val https = RouterEndpoints.healthy(RouterEndpoints.HTTPS)
        for (base in RouterEndpoints.ALL) {
            if (base == RouterEndpoints.VPS && https) continue
            if (base == RouterEndpoints.HTTPS && !https) continue
            if (!RouterEndpoints.healthy(base)) continue
            val arr = runCatching { client(c, base).schedules().optJSONArray("items") }.getOrNull() ?: continue
            for (i in 0 until arr.length()) {
                val j = arr.getJSONObject(i)
                val s = SItem(base, j.getString("id"), j.optString("text"), j.optString("kind"), j.optLong("at"), j.optString("status"),
                    j.optString("task_id").takeIf { it.isNotBlank() && it != "null" }, j.optString("result"), j.optString("device"))
                val prev = out[s.id]
                if (prev == null || prev.status == "fired_elsewhere" || (prev.status == "pending" && s.status != "pending" && s.status != "fired_elsewhere")) out[s.id] = s
            }
        }
        out.values.sortedBy { it.at }
    }

    suspend fun cancel(c: Context, s: SItem): Boolean = withContext(Dispatchers.IO) {
        runCatching { client(c, s.base).cancelSchedule(s.id).optString("status") == "cancelled" }.getOrDefault(false)
    }

    /** Delivers fired items of this phone into the chat (and a notification). Returns the task ids delivered. */
    private val pollLock = kotlinx.coroutines.sync.Mutex()
    suspend fun pollFired(c: Context, repo: ChatRepository): List<String> = pollLock.withLock { pollFiredLocked(c, repo) }
    private suspend fun pollFiredLocked(c: Context, repo: ChatRepository): List<String> {
        val app = c.applicationContext
        if (!RouterStore.enabled(app)) return emptyList()
        val me = RouterStore.deviceName(app)
        val done = RouterStore.delivered(app)
        val got = mutableListOf<String>()
        for (s in list(app)) {
            if (s.device != me || s.id in done) continue
            if (s.status == "pending") { wakeAt(app, s.id, s.at * 1000); continue }
            if (s.status == "cancelled" || s.status == "fired_elsewhere") { RouterStore.markDelivered(app, s.id); continue }
            val tid = s.taskId ?: continue
            if (s.status !in setOf("fired", "failed", "running")) continue
            val cid = RouterStore.origin(app, s.id) ?: scheduleConversation(app, repo)
            val msg = repo.addMessage(cid, MessageRole.ASSISTANT, RouterStore.marker(tid))
            val target = if (msg == ChatRepository.NO_MESSAGE) scheduleConversation(app, repo, fresh = true).also { repo.addMessage(it, MessageRole.ASSISTANT, RouterStore.marker(tid)) } else cid
            RouterStore.markDelivered(app, s.id)
            start(app, RTask(tid, s.base, target, s.text, status = "routing", scheduled = true))
            got += tid
        }
        return got
    }

    private suspend fun scheduleConversation(c: Context, repo: ChatRepository, fresh: Boolean = false): Long {
        if (!fresh) RouterStore.scheduleConversation(c)?.let { return it }
        val id = repo.createConversation("Расписание")
        RouterStore.setScheduleConversation(c, id); return id
    }

    suspend fun awaitSettled(ids: List<String>, ms: Long) {
        withTimeoutOrNull(ms) { while (ids.any { id -> RouterStore.task(id)?.let { !it.terminal && it.status != "needs_confirmation" && it.status != "needs_input" } == true }) delay(1000) }
    }

    // ---------------- background delivery (WorkManager) ----------------
    fun ensureWorker(c: Context) {
        if (!RouterStore.enabled(c)) return
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("terhon-router-poll", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RouterPollWorker>(15, TimeUnit.MINUTES).build())
    }
    fun wakeAt(c: Context, scheduleId: String, atMillis: Long) {
        val delayMs = (atMillis - System.currentTimeMillis()).coerceAtLeast(0) + 20_000
        WorkManager.getInstance(c).enqueueUniqueWork("terhon-router-at-$scheduleId", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<RouterPollWorker>().setInitialDelay(delayMs, TimeUnit.MILLISECONDS).build())
    }
}

class RouterPollWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val ids = RouterHub.pollFired(applicationContext, AppGraph.chats)
        RouterHub.awaitSettled(ids, 90_000)
        Result.success()
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
    catch (e: Exception) { Result.retry() }
}
