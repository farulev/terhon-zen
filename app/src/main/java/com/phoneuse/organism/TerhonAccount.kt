package com.phoneuse.organism

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.phoneuse.auth.Pkce
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Cookie
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** First-party account only. Never forwards credentials to model providers. */
object TerhonAccount {
    private const val BASE = "https://terhon.com"
    private val secret = KeystoreSecretBox("terhon_account_v1")
    private val lock = Mutex()
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(25, TimeUnit.SECONDS).build()
    private val json = "application/json".toMediaType()
    data class State(val signedIn: Boolean = false, val message: String = "", val accountId:String?=null, val email:String?=null, val name:String?=null, val plan:String?=null, val image:String?=null,
                     /** From /api/app/config: badge text, unlimited flag and the usage balance of the current plan. */
                     val badge:String?=null, val unlimited:Boolean=false, val balance:Double=0.0, val max:Double=0.0) {
        /** "free" (or unknown) means no paid subscription; anything else (pro, max, team...) is paid. */
        val paid: Boolean get() = signedIn && !plan.isNullOrBlank() && !plan.equals("free", ignoreCase = true)
        val planLabel: String get() = when {
            !signedIn -> "Not signed in"
            plan.isNullOrBlank() -> "Unavailable"
            else -> plan.replaceFirstChar { it.uppercase() }
        }
    }
    private val state = MutableStateFlow(State())
    val status = state.asStateFlow()
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("terhon_account", Context.MODE_PRIVATE)
    private fun validCookie(n: String, v: String) =
        n in setOf("better-auth.session_token", "__Secure-better-auth.session_token") &&
            v.isNotBlank() && v.length < 8192 && v.all { it.code in 33..126 && it != ';' && it != ',' }
    private fun verify(n: String, v: String): State {
        check(validCookie(n, v))
        val req = Request.Builder().url("$BASE/api/app/config").header("Cookie", "$n=$v").build()
        return http.newCall(req).execute().use { r ->
            check(r.isSuccessful)
            val u = JSONObject(r.body.string()).optJSONObject("user") ?: error("No account")
            check(u.optString("id").isNotBlank())
            val id = u.getString("id")
            val image = ProfileAvatar.allowed(u.optString("image")) ?: ProfileAvatar.allowed(u.optString("picture")) ?: sessionImage(n, v, id)
            State(true, if (u.optBoolean("termsAccepted")) "Signed in to Terhon" else "Signed in. Review current terms on terhon.com.", id,u.optString("email").takeIf{it.isNotBlank()},u.optString("name").takeIf{it.isNotBlank()},u.optString("plan").takeIf{it.isNotBlank()},image,
                u.optString("badge").takeIf{it.isNotBlank()&&it!="null"},u.optBoolean("unlimited"),u.optDouble("balance",0.0).takeIf{!it.isNaN()}?:0.0,u.optDouble("max",0.0).takeIf{!it.isNaN()}?:0.0)
        }
    }
    /** Optional existing first-party auth-session response; match the already verified account. */
    private fun sessionImage(n:String,v:String,id:String):String? = runCatching {
        val req = Request.Builder().url("$BASE/api/auth/get-session").header("Cookie","$n=$v").build()
        http.newBuilder().callTimeout(5,TimeUnit.SECONDS).build().newCall(req).execute().use { r ->
            if (!r.isSuccessful) return@use null
            val u = JSONObject(r.body.string()).optJSONObject("user") ?: return@use null
            if (u.optString("id") != id) return@use null
            ProfileAvatar.allowed(u.optString("image")) ?: ProfileAvatar.allowed(u.optString("picture"))
        }
    }.getOrNull()
    private fun save(c: Context, n: String, v: String) {
        val verified = verify(n, v)
        val data = JSONObject().put("name", n).put("value", v).toString()
        check(prefs(c).edit().putString("session", secret.seal(data)).commit())
        remember(c, verified)
        state.value = verified
        AccountSyncScheduler.kick(c)
    }
    /** Read only for the first-party HTTPS API, never for a provider or tool. */
    suspend fun sessionHeader(c: Context): String? = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val raw = prefs(c).getString("session", null) ?: return@runCatching null
                val o = JSONObject(secret.open(raw) ?: return@runCatching null)
                val n = o.getString("name")
                val v = o.getString("value")
                if (validCookie(n, v)) "$n=$v" else null
            }.getOrNull()
        }
    }
    suspend fun refresh(c: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                val raw = prefs(c).getString("session", null)
                if (raw == null) state.value = State()
                else {
                    val o = JSONObject(secret.open(raw) ?: error("Session unreadable"))
                    state.value = verify(o.getString("name"), o.getString("value")).also { remember(c, it) }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                // Fix (alpha113): offline, a saved session used to show as signed out and the plan vanished.
                // Show the last verified account (display fields only, no secrets) until the server answers again.
                state.value = lastKnown(c) ?: State(false, "Saved account unavailable. Check your connection.")
            }
        }
    }
    /** Non-secret display copy of the last verified account, for offline display only. */
    private fun remember(c: Context, s: State) {
        val o = JSONObject().put("id", s.accountId).put("email", s.email).put("name", s.name).put("plan", s.plan)
            .put("badge", s.badge).put("unlimited", s.unlimited).put("balance", s.balance).put("max", s.max)
        prefs(c).edit().putString("last_account", o.toString()).apply()
    }
    private fun lastKnown(c: Context): State? = runCatching {
        if (prefs(c).getString("session", null) == null) return@runCatching null
        val o = JSONObject(prefs(c).getString("last_account", null) ?: return@runCatching null)
        fun str(k: String) = o.optString(k).takeIf { it.isNotBlank() && it != "null" }
        State(true, "Offline. Showing your last known account status.", str("id"), str("email"), str("name"), str("plan"), null,
            str("badge"), o.optBoolean("unlimited"), o.optDouble("balance", 0.0), o.optDouble("max", 0.0))
    }.getOrNull()
    suspend fun email(c: Context, email: String, password: String) = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                val data = JSONObject().put("email", email.trim()).put("password", password)
                val req = Request.Builder().url("$BASE/api/auth/sign-in/email").header("Origin", BASE)
                    .post(data.toString().toRequestBody(json)).build()
                http.newCall(req).execute().use { r ->
                    check(r.isSuccessful)
                    val cookie = Cookie.parseAll(req.url, r.headers).firstOrNull {
                        validCookie(it.name, it.value) && it.secure
                    } ?: error("No session")
                    save(c, cookie.name, cookie.value)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { state.value = State(false, "Sign-in failed. Check credentials and connection.") }
        }
    }
    suspend fun google(c: Context): Intent = withContext(Dispatchers.IO) {
        lock.withLock {
            val codes = Pkce.generate()
            check(prefs(c).edit().putString("pending", secret.seal(codes.verifier))
                .putLong("pendingTime", System.currentTimeMillis()).commit())
            Intent(Intent.ACTION_VIEW, Uri.parse("$BASE/api/app/handoff/start").buildUpon()
                .appendQueryParameter("provider", "google").appendQueryParameter("challenge", codes.challenge).build())
        }
    }
    suspend fun complete(c: Context, uri: Uri) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (uri.scheme != "terhon" || uri.host != "auth" || !uri.path.isNullOrEmpty()) return@withLock
            val code = uri.getQueryParameter("code") ?: return@withLock
            if (!code.matches(Regex("[A-Za-z0-9_-]{43}"))) return@withLock
            val p = prefs(c)
            if (System.currentTimeMillis() - p.getLong("pendingTime", 0) !in 0L..900_000L) return@withLock
            val verifier = p.getString("pending", null)?.let(secret::open) ?: return@withLock
            check(p.edit().remove("pending").remove("pendingTime").commit())
            try {
                val body = JSONObject().put("code", code).put("verifier", verifier)
                val req = Request.Builder().url("$BASE/api/app/handoff/exchange").post(body.toString().toRequestBody(json)).build()
                http.newCall(req).execute().use { r ->
                    check(r.isSuccessful)
                    val o = JSONObject(r.body.string())
                    save(c, o.getString("name"), o.getString("value"))
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { state.value = State(false, "Google sign-in expired or failed. Try again.") }
        }
    }
    suspend fun forget(c: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            AccountSync.disable(c)
            prefs(c).edit().clear().commit()
            c.getSharedPreferences("terhon_server_chats", Context.MODE_PRIVATE).edit().clear().commit()
            state.value = State()
        }
    }
}
