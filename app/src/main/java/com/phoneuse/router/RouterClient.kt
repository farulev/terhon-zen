package com.phoneuse.router

// Terhon intent router client (contract v1 + SCHEDULE_V1). alpha115: wired into the main chat (ChatViewModel.send).
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class RouterEvent {
    data class Routed(val capability: String, val title: String, val where: String, val risk: String) : RouterEvent()
    data class Progress(val text: String) : RouterEvent()
    data class NeedsConfirmation(val summary: String, val preflight: String?) : RouterEvent()
    data class NeedsInput(val question: String, val need: String) : RouterEvent()
    data class WaitingForPc(val text: String) : RouterEvent()
    data class Running(val where: String) : RouterEvent()
    data class Result(val answer: String) : RouterEvent()
    data class Failed(val error: String) : RouterEvent()
    data class Finished(val status: String) : RouterEvent()
}

/** Router endpoints in priority order (alpha117): public HTTPS first (no Tailscale needed), then the VPS and the PC over
 *  Tailscale, then the PC over USB; the caller falls back to the plain chat when none answers. Same phone token everywhere
 *  (the PC mirrors the VPS devices). */
object RouterEndpoints {
    /** Caddy on the VPS, Let's Encrypt cert of terhon.com, reverse-proxied to the router; every request needs the token. */
    const val HTTPS = "https://terhon.com/terhon-router"
    /** Tailscale Funnel on the PC (public HTTPS, valid ts.net cert, no Tailscale needed on the phone); works without the VPS. */
    const val PC_PUBLIC = "https://desktop-5g4e4ps.tail8fc8d1.ts.net:8443/terhon-router"
    const val VPS = "http://100.75.37.50:18530"
    const val PC = "http://100.121.186.105:18530"
    /** Last resort: the PC router through "adb reverse tcp:18530 tcp:18530" while the phone is on the PC's USB (no Tailscale needed). */
    const val USB = "http://127.0.0.1:18530"
    val ALL = listOf(PC_PUBLIC, HTTPS, VPS, PC, USB)
    /** The paired device token (set by RouterStore). The public route answers /v1/health only with it. */
    @Volatile var token: String? = null
    private val probe = OkHttpClient.Builder().connectTimeout(2500, TimeUnit.MILLISECONDS).readTimeout(2500, TimeUnit.MILLISECONDS).build()
    private val probeTls = probe.newBuilder().connectTimeout(5000, TimeUnit.MILLISECONDS).readTimeout(5000, TimeUnit.MILLISECONDS).build()
    @Volatile private var cached: Pair<String, Long>? = null

    /** Paired: the router must accept our token (200). Not paired yet: 401 from the public route still means it is
     *  reachable, so pairing can go over HTTPS. */
    fun healthy(base: String): Boolean = try {
        val tok = token
        (if (base.startsWith("https")) probeTls else probe).newCall(Request.Builder().url("$base/v1/health")
            .apply { tok?.let { header("Authorization", "Bearer " + it) } }.build()).execute()
            .use { it.isSuccessful || (tok == null && it.code == 401) }
    } catch (_: Exception) { false }
    fun label(base: String): String = when (base) { HTTPS -> "HTTPS"; PC_PUBLIC -> "ПК (HTTPS)"; VPS -> "Tailscale"; PC -> "ПК (Tailscale)"; USB -> "ПК (USB)"; else -> base }

    /** First router whose /v1/health answers, or null if none. Blocking: call from Dispatchers.IO. */
    fun pick(fresh: Boolean = false): String? {
        val c = cached
        if (!fresh && c != null && System.currentTimeMillis() - c.second < 45_000) return c.first
        for (base in ALL) if (healthy(base)) { cached = base to System.currentTimeMillis(); return base }
        cached = null
        return null
    }
    fun forget() { cached = null }
}

class RouterHttpException(val code: Int, msg: String) : Exception(msg)

class RouterClient(private val baseUrl: String, private val token: String?) {
    private val json = "application/json".toMediaType()

    private fun req(path: String) = Request.Builder().url(baseUrl + path).apply { token?.let { header("Authorization", "Bearer $it") } }
    private fun call(r: Request): JSONObject = HTTP.newCall(r).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw RouterHttpException(resp.code, "router " + resp.code)
        if (body.isBlank()) JSONObject() else JSONObject(body)
    }
    private fun post(path: String, body: JSONObject) = call(req(path).post(body.toString().toRequestBody(json)).build())
    private fun get(path: String) = call(req(path).get().build())

    /** One-time pairing with the code from "router.py pair-code". Returns the device token, or null for a wrong/expired code. */
    fun pair(code: String, device: String): String? = try {
        post("/v1/pair", JSONObject().put("code", code).put("device", device)).optString("token").ifEmpty { null }
    } catch (e: RouterHttpException) { if (e.code == 403) null else throw e }

    fun submit(text: String): String = post("/v1/tasks", JSONObject().put("text", text)).getString("id")
    fun task(id: String): JSONObject = get("/v1/tasks/$id")
    fun confirm(taskId: String, approve: Boolean) = post("/v1/tasks/$taskId/confirm", JSONObject().put("approve", approve))
    fun answer(taskId: String, text: String) = post("/v1/tasks/$taskId/answer", JSONObject().put("text", text))
    fun cancel(taskId: String) = post("/v1/tasks/$taskId/cancel", JSONObject())

    fun schedule(text: String, atEpochSec: Long?): JSONObject =
        post("/v1/schedule", JSONObject().put("text", text).apply { if (atEpochSec != null) put("at", atEpochSec) })
    fun schedules(): JSONObject = get("/v1/schedule")
    fun cancelSchedule(id: String): JSONObject = post("/v1/schedule/$id/cancel", JSONObject())

    /** Blocking SSE reader; returns the last seq seen. Resume with afterSeq after a disconnect (the server replays). */
    fun stream(taskId: String, afterSeq: Int = 0, onEvent: (RouterEvent, Int) -> Unit): Int {
        var last = afterSeq
        SSE.newCall(req("/v1/tasks/$taskId/events?after=$afterSeq").build()).execute().use { r ->
            if (!r.isSuccessful) throw RouterHttpException(r.code, "events " + r.code)
            val src = r.body!!.source(); var type = ""; var data = ""
            while (!src.exhausted()) {
                val line = src.readUtf8Line() ?: break
                when {
                    line.startsWith("event: ") -> type = line.removePrefix("event: ")
                    line.startsWith("data: ") -> data = line.removePrefix("data: ")
                    line.isEmpty() && data.isNotEmpty() -> {
                        if (type == "end") return last
                        val e = JSONObject(data); val seq = e.optInt("seq"); if (seq > 0) last = seq
                        when (type) {
                            "routed" -> onEvent(RouterEvent.Routed(e.optString("capability"), e.optString("title"), e.optString("where"), e.optString("risk")), seq)
                            "progress" -> onEvent(RouterEvent.Progress(e.optString("text")), seq)
                            "result" -> onEvent(RouterEvent.Result(e.optString("answer")), seq)
                            "status" -> when (val st = e.optString("status")) {
                                "needs_confirmation" -> onEvent(RouterEvent.NeedsConfirmation(e.optString("summary"), e.optJSONObject("preflight")?.toString()), seq)
                                "needs_input" -> onEvent(RouterEvent.NeedsInput("", e.optString("need")), seq)
                                "waiting_for_pc" -> onEvent(RouterEvent.WaitingForPc("ПК не на связи, задача запустится, когда он включится"), seq)
                                "running" -> onEvent(RouterEvent.Running(e.optString("where")), seq)
                                "failed" -> onEvent(RouterEvent.Failed(e.optString("error")), seq)
                                "done", "cancelled", "rejected" -> onEvent(RouterEvent.Finished(st), seq)
                            }
                        }
                        type = ""; data = ""
                    }
                }
            }
        }
        return last
    }

    companion object {
        private val HTTP = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build()
        private val SSE = HTTP.newBuilder().readTimeout(60, TimeUnit.SECONDS).build()
    }
}
