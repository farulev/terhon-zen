package com.phoneuse.remote

import android.app.Activity
import android.content.Context
import android.os.PowerManager
import android.util.Base64
import com.phoneuse.agent.GlobalAction
import com.phoneuse.screen.UiNode
import com.phoneuse.security.KeystoreSecretBox
import com.phoneuse.service.PhoneUseAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Owner-paired remote control of THIS phone by the owner's PC agents, with no cable and no Tailscale app.
 *
 * Transport: the phone makes OUTBOUND https long-polls to a PC relay (first the public Funnel URL, then any
 * fallback URLs saved at pairing). Nothing listens on the phone. Commands run through the existing
 * AccessibilityService (gestures, text, global actions, UI tree, takeScreenshot: no MediaProjection prompt).
 *
 * Safety: nothing runs until the owner taps Allow in [RemotePairActivity]; the per-device token lives in the
 * Keystore box; the owner can Disconnect there at any time; secure screens (FLAG_SECURE) return no pixels;
 * the loop only runs while the accessibility service is connected.
 */
object RemoteControlClient {
    private val secret = KeystoreSecretBox("terhon_remote_control_v1")
    private val json = "application/json".toMediaType()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile var status: String = "not paired"
        private set

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("terhon_remote_control", Context.MODE_PRIVATE)

    data class Pairing(val id: String, val token: String, val urls: List<String>, val name: String)

    fun pairing(c: Context): Pairing? = runCatching {
        val raw = prefs(c).getString("pairing", null) ?: return null
        val o = JSONObject(secret.open(raw) ?: return null)
        val urls = o.getJSONArray("urls").let { a -> (0 until a.length()).map { a.getString(it) } }
        Pairing(o.getString("id"), o.getString("token"), urls, o.optString("name"))
    }.getOrNull()

    private fun urlAllowed(u: String): Boolean =
        u.startsWith("https://") || u.startsWith("http://10.0.2.2") || u.startsWith("http://100.121.186.105") ||
            u.startsWith("http://127.0.0.1") || u.startsWith("http://localhost")

    /** Exchanges a one-time pairing code for a per-device token. Only called after the owner taps Allow. */
    suspend fun pair(c: Context, urls: List<String>, code: String, name: String): String = withContext(Dispatchers.IO) {
        val http = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).followRedirects(false).build()
        var lastError = "no relay url"
        for (base in urls.filter(::urlAllowed)) {
            try {
                val body = JSONObject().put("code", code).put("name", name).put("model", android.os.Build.MODEL)
                val req = Request.Builder().url(base.trimEnd('/') + "/relay/v1/pair").post(body.toString().toRequestBody(json)).build()
                http.newCall(req).execute().use { r ->
                    val t = r.body?.string().orEmpty()
                    if (!r.isSuccessful) { lastError = "HTTP " + r.code; return@use }
                    val o = JSONObject(t)
                    val p = JSONObject().put("id", o.getString("id")).put("token", o.getString("token"))
                        .put("urls", JSONArray(urls.filter(::urlAllowed))).put("name", name)
                    check(prefs(c).edit().putString("pairing", secret.seal(p.toString())).commit())
                    start(c)
                    return@withContext "ok"
                }
            } catch (e: Exception) { lastError = e.javaClass.simpleName + ": " + (e.message ?: "") }
        }
        "failed: " + lastError
    }

    fun disconnect(c: Context) {
        job?.cancel(); job = null
        runCatching { c.stopService(android.content.Intent(c, RemoteControlService::class.java)) }
        prefs(c).edit().remove("pairing").commit()
        status = "not paired"
    }

    /** Idempotent. Called when the accessibility service connects, after pairing, on boot and after an update. */
    fun start(c: Context) {
        val ctx = c.applicationContext
        if (pairing(ctx) == null) { status = "not paired"; return }
        // Prefer a foreground service so the OS keeps the long-poll alive; fall back to the plain loop.
        val fg = runCatching { androidx.core.content.ContextCompat.startForegroundService(ctx, android.content.Intent(ctx, RemoteControlService::class.java)) }.isSuccess
        if (!fg) startLoop(ctx)
    }

    @Volatile private var currentCall: okhttp3.Call? = null
    @Volatile private var netChanged = false
    private var netCallbackRegistered = false

    private fun watchNetwork(c: Context) {
        if (netCallbackRegistered) return
        netCallbackRegistered = true
        runCatching {
            val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            cm.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) { netChanged = true; currentCall?.cancel() }
            })
        }
    }

    @Synchronized fun startLoop(c: Context) {
        val ctx = c.applicationContext
        if (job?.isActive == true) return
        val p = pairing(ctx) ?: run { status = "not paired"; return }
        watchNetwork(ctx)
        job = scope.launch { loop(ctx, p) }
    }

    @Synchronized fun stop() { job?.cancel(); job = null; if (status != "not paired") status = "stopped" }

    private suspend fun loop(c: Context, p: Pairing) {
        val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).build()
        var backoff = 1000L
        var urlIdx = 0
        var results = JSONArray()
        while (currentCoroutineContext().isActive) {
            val base = p.urls[urlIdx % p.urls.size].trimEnd('/')
            try {
                val svc = PhoneUseAccessibilityService.instance
                val body = JSONObject().put("results", results).put("a11y", svc != null)
                    .put("model", android.os.Build.MODEL).put("brand", android.os.Build.BRAND)
                    .put("android", android.os.Build.VERSION.RELEASE)
                val req = Request.Builder().url(base + "/relay/v1/poll")
                    .header("Authorization", "Bearer " + p.token).post(body.toString().toRequestBody(json)).build()
                val call = http.newCall(req); currentCall = call
                val text = call.execute().use { r ->
                    if (r.code == 401 || r.code == 403) { status = "revoked by PC"; prefs(c).edit().remove("pairing").commit(); return }
                    if (!r.isSuccessful) error("HTTP " + r.code)
                    r.body?.string().orEmpty()
                }
                results = JSONArray()
                status = "online via " + base.substringAfter("//").substringBefore("/")
                backoff = 1000L
                val cmds = JSONObject(text).optJSONArray("commands") ?: JSONArray()
                for (i in 0 until cmds.length()) {
                    val cmd = cmds.getJSONObject(i)
                    val out = JSONObject().put("cid", cmd.optString("cid"))
                    try { out.put("ok", true).put("data", kotlinx.coroutines.withTimeout(30000L) { execute(c, cmd) }) }
                    catch (e: Exception) { if (!currentCoroutineContext().isActive) throw e; out.put("ok", false).put("error", e.javaClass.simpleName + ": " + (e.message ?: "timeout 30s")) }
                    results.put(out)
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                if (netChanged) { netChanged = false; status = "network changed, reconnecting"; delay(500); continue }
                status = "reconnecting (" + e.javaClass.simpleName + ")"
                urlIdx++
                delay(backoff); backoff = (backoff * 2).coerceAtMost(30000L)
            }
        }
    }

    private fun flatten(n: UiNode, out: MutableList<UiNode>) { out.add(n); n.children.forEach { flatten(it, out) } }

    private suspend fun nodes(): Pair<List<UiNode>, com.phoneuse.screen.ScreenSnapshot> {
        val svc = PhoneUseAccessibilityService.instance ?: throw IllegalStateException("accessibility service is off")
        val snap = svc.controller.snapshot()
        val all = mutableListOf<UiNode>(); snap.roots.forEach { flatten(it, all) }
        return all.filter { !it.covered && !it.bounds.isEmpty } to snap
    }

    private fun nodeJson(i: Int, n: UiNode) = JSONObject().put("i", i).put("text", n.text ?: "").put("desc", n.contentDescription ?: "")
        .put("id", n.viewId ?: "").put("cls", n.className ?: "").put("clickable", n.clickable).put("editable", n.editable)
        .put("scrollable", n.scrollable).put("password", n.password).put("cx", n.bounds.centerX).put("cy", n.bounds.centerY)
        .put("bounds", JSONArray(listOf(n.bounds.left, n.bounds.top, n.bounds.right, n.bounds.bottom)))

    private suspend fun execute(c: Context, cmd: JSONObject): JSONObject {
        val svc = PhoneUseAccessibilityService.instance
        val op = cmd.getString("op")
        if (op == "ping") return JSONObject().put("pong", true).put("a11y", svc != null)
        if (op == "wake") return wake(c, svc)
        if (svc == null) throw IllegalStateException("accessibility service is off: owner must enable it in Settings > Accessibility")
        val ctl = svc.controller
        return when (op) {
            "info" -> {
                val (_, snap) = nodes()
                JSONObject().put("package", snap.packageName ?: "").put("width", snap.displayWidth).put("height", snap.displayHeight)
                    .put("keyboard", snap.keyboardVisible).put("model", android.os.Build.MODEL).put("android", android.os.Build.VERSION.RELEASE)
                    .put("screen_on", (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive)
                    .put("locked", (c.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).isKeyguardLocked)
                    .put("secure_lock", (c.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).isDeviceSecure)
            }
            "ui" -> {
                val (list, snap) = nodes()
                val arr = JSONArray(); list.forEachIndexed { i, n -> if (n.isActionable || !n.text.isNullOrBlank() || !n.contentDescription.isNullOrBlank()) arr.put(nodeJson(i, n)) }
                JSONObject().put("package", snap.packageName ?: "").put("width", snap.displayWidth).put("height", snap.displayHeight).put("nodes", arr)
            }
            "shot" -> {
                val bytes = ctl.screenshot() ?: throw IllegalStateException("no screenshot (secure screen, screen off, or locked)")
                JSONObject().put("jpeg_b64", Base64.encodeToString(bytes, Base64.NO_WRAP))
            }
            "tap" -> JSONObject().put("done", ctl.tap(cmd.getInt("x"), cmd.getInt("y")))
            "long_press" -> JSONObject().put("done", ctl.longPress(cmd.getInt("x"), cmd.getInt("y")))
            "swipe" -> JSONObject().put("done", ctl.swipe(cmd.getInt("x1"), cmd.getInt("y1"), cmd.getInt("x2"), cmd.getInt("y2"), cmd.optLong("ms", 300)))
            "scroll" -> JSONObject().put("done", ctl.scroll(null, cmd.optString("direction", "down")))
            "tap_text" -> {
                val q = cmd.getString("text").lowercase(); val exact = cmd.optBoolean("exact", false)
                val (list, _) = nodes()
                val n = list.firstOrNull { x -> listOf(x.text, x.contentDescription).any { v -> v != null && v.isNotBlank() && (if (exact) v.lowercase() == q else v.lowercase().contains(q)) } }
                    ?: throw IllegalStateException("text not found")
                JSONObject().put("done", ctl.tap(n.bounds.centerX, n.bounds.centerY)).put("x", n.bounds.centerX).put("y", n.bounds.centerY)
            }
            "type" -> {
                val (list, _) = nodes()
                val n = list.firstOrNull { it.editable && it.focused } ?: list.firstOrNull { it.editable } ?: throw IllegalStateException("no editable field on screen")
                JSONObject().put("done", ctl.setText(n, cmd.getString("text")))
            }
            "enter" -> {
                val (list, _) = nodes()
                val n = list.firstOrNull { it.editable && it.focused } ?: throw IllegalStateException("no focused field")
                JSONObject().put("done", ctl.imeEnter(n))
            }
            "key" -> {
                val a = when (cmd.getString("key").uppercase().removePrefix("KEYCODE_")) {
                    "BACK" -> GlobalAction.BACK; "HOME" -> GlobalAction.HOME; "RECENTS", "APP_SWITCH" -> GlobalAction.RECENTS
                    "NOTIFICATIONS" -> GlobalAction.NOTIFICATIONS; "QUICK_SETTINGS" -> GlobalAction.QUICK_SETTINGS
                    else -> throw IllegalArgumentException("unsupported key")
                }
                JSONObject().put("done", ctl.globalAction(a))
            }
            "open" -> {
                val want = cmd.getString("app").trim(); val low = want.lowercase()
                val apps = ctl.installedApps()
                val hit = apps.firstOrNull { it.packageName == want } ?: apps.firstOrNull { it.label.lowercase() == low }
                    ?: apps.firstOrNull { it.label.lowercase().contains(low) } ?: apps.firstOrNull { it.packageName.lowercase().contains(low.replace(" ", "")) }
                    ?: throw IllegalStateException("app not found")
                JSONObject().put("package", hit.packageName).put("label", hit.label).put("done", ctl.launchApp(hit.packageName, cmd.optBoolean("fresh", false)))
            }
            "open_uri" -> JSONObject().put("done", ctl.openUri(cmd.getString("uri")))
            "apps" -> JSONObject().put("apps", JSONArray(ctl.installedApps().map { JSONObject().put("package", it.packageName).put("label", it.label) }))
            else -> throw IllegalArgumentException("unknown op " + op)
        }
    }

    /** Wakes the screen. Swipes the lock screen away ONLY when no PIN/pattern/password is set; never touches credentials. */
    @Suppress("DEPRECATION")
    private suspend fun wake(c: Context, svc: PhoneUseAccessibilityService?): JSONObject {
        val pm = c.getSystemService(Context.POWER_SERVICE) as PowerManager
        val kg = c.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        if (!pm.isInteractive) {
            val wl = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "terhon:remote-wake")
            wl.acquire(5000)
        }
        delay(700)
        var swiped = false
        if (kg.isKeyguardLocked && !kg.isDeviceSecure && svc != null) {
            val h = c.resources.displayMetrics.heightPixels; val w = c.resources.displayMetrics.widthPixels
            svc.controller.swipe(w / 2, (h * 0.85).toInt(), w / 2, (h * 0.2).toInt(), 250); swiped = true; delay(700)
        }
        return JSONObject().put("screen_on", pm.isInteractive).put("locked", kg.isKeyguardLocked).put("secure_lock", kg.isDeviceSecure).put("swiped", swiped)
    }
}
