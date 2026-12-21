package com.phoneuse.organism

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** HTTPS transport prototype. Run heartbeat only during an explicitly enabled device session.
 * No screen content or device actions are transmitted by this version. */
object PhoneGatewayClient {
    private const val BASE = "https://terhon.com/api/app/devices"
    private val secret = KeystoreSecretBox("terhon_phone_gateway_v1")
    private val http = OkHttpClient.Builder().followRedirects(false)
        .followSslRedirects(false).callTimeout(15, TimeUnit.SECONDS).build()
    private val json = "application/json".toMediaType()
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("terhon_phone_gateway", Context.MODE_PRIVATE)
    private fun post(body: JSONObject, header: String, value: String): Pair<Int, JSONObject> {
        val req = Request.Builder().url(BASE).header(header, value)
            .post(body.toString().toRequestBody(json)).build()
        return http.newCall(req).execute().use { r ->
            r.code to (runCatching { JSONObject(r.body.string()) }.getOrElse { JSONObject() })
        }
    }

    fun linked(c: Context, account: String): Boolean = runCatching {
        val raw = prefs(c).getString("device", null) ?: return@runCatching false
        val data = JSONObject(secret.open(raw) ?: return@runCatching false)
        data.optString("account") == account &&
            Regex("[A-Za-z0-9_-]{43}").matches(data.optString("token"))
    }.getOrDefault(false)

    /** Call only after the user enables device linking in Terhon. */
    suspend fun register(c: Context, name: String, consent: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!consent) return@withContext false
        val account = TerhonAccount.status.value.accountId ?: return@withContext false
        val cookie = TerhonAccount.sessionHeader(c) ?: return@withContext false
        val (code, body) = post(JSONObject().put("action","register").put("consent",true).put("name",name), "Cookie",cookie)
        if (code != 201) return@withContext false
        val token = body.getString("deviceToken")
        if (!Regex("[A-Za-z0-9_-]{43}").matches(token)) return@withContext false
        val data = JSONObject().put("account",account).put("id",body.getString("deviceId")).put("token",token)
        prefs(c).edit().putString("device",secret.seal(data.toString())).commit()
    }

    /** The caller owns a cancellable session scope and a visible stop control. */
    suspend fun heartbeat(c: Context, diagnostics: () -> JSONObject, report: (String) -> Unit) = withContext(Dispatchers.IO) {
        var backoff = 1000L
        while (currentCoroutineContext().isActive) {
            try {
                val stored = prefs(c).getString("device",null) ?: break
                val data = JSONObject(secret.open(stored) ?: break)
                if (data.getString("account") != TerhonAccount.status.value.accountId) {
                    report("account_changed"); break
                }
                val (code, _) = post(JSONObject().put("action","heartbeat").put("diagnostics",diagnostics()),
                    "Authorization","Bearer ${data.getString("token")}")
                if (code == 401 || code == 403) { report("device_auth_failed"); break }
                if (code !in 200..299) error("HTTP $code")
                report("online")
                backoff = 1000L
                delay(20000)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                report("reconnecting")
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(60000)
            }
        }
    }

    /** Persistent diagnostics channel. Caller must keep a visible, cancellable session. */
    suspend fun liveSession(c: Context, diagnostics: () -> JSONObject, report: (String) -> Unit) =
        withContext(Dispatchers.IO) {
            var backoff = 1000L
            val client = http.newBuilder().callTimeout(0, TimeUnit.MILLISECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS).pingInterval(20, TimeUnit.SECONDS).build()
            while (currentCoroutineContext().isActive) {
                val stored = prefs(c).getString("device", null) ?: break
                val data = JSONObject(secret.open(stored) ?: break)
                val account = data.getString("account")
                if (account != TerhonAccount.status.value.accountId) { report("account_changed"); break }
                val ready = java.util.concurrent.atomic.AtomicBoolean(false)
                val done = kotlinx.coroutines.CompletableDeferred<Int>()
                val request = Request.Builder().url("wss://terhon.com/api/app/devices/live")
                    .header("Authorization", "Bearer ${data.getString("token")}").build()
                val ws = client.newWebSocket(request, object : okhttp3.WebSocketListener() {
                    override fun onMessage(webSocket: okhttp3.WebSocket, text: String) {
                        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
                        if (msg.optString("type") == "ready" && msg.optInt("protocol") == 1) ready.set(true)
                    }
                    override fun onFailure(webSocket: okhttp3.WebSocket, t: Throwable, response: okhttp3.Response?) {
                        done.complete(response?.code ?: 0)
                    }
                    override fun onClosed(webSocket: okhttp3.WebSocket, code: Int, reason: String) { done.complete(code) }
                    override fun onClosing(webSocket: okhttp3.WebSocket, code: Int, reason: String) { webSocket.close(code, null) }
                })
                var connected = false
                var last = ""
                try {
                    var startupTicks = 0
                    while (!done.isCompleted && currentCoroutineContext().isActive) {
                        if (TerhonAccount.status.value.accountId != account) { report("account_changed"); return@withContext }
                        if (ready.get()) {
                            if (!connected) { connected = true; report("online"); backoff = 1000L }
                            val state = diagnostics().toString()
                            if (state != last) {
                                if (!ws.send(JSONObject().put("type","diagnostics").put("diagnostics",JSONObject(state)).toString())) break
                                last = state
                            }
                        } else if (++startupTicks >= 15) break
                        delay(1000)
                    }
                    if (done.isCompleted && done.await() in setOf(401,403,4003,4001)) { report("device_auth_or_session_ended"); break }
                } finally { ws.cancel() }
                report("reconnecting")
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(60000)
            }
        }

    suspend fun revoke(c: Context): Boolean = withContext(Dispatchers.IO) {
        val stored = prefs(c).getString("device",null) ?: return@withContext true
        val data = JSONObject(secret.open(stored) ?: return@withContext false)
        val cookie = TerhonAccount.sessionHeader(c) ?: return@withContext false
        val (code, _) = post(JSONObject().put("action","revoke").put("deviceId",data.getString("id")),"Cookie",cookie)
        if (code == 200 || code == 404) prefs(c).edit().remove("device").commit() else false
    }
}
