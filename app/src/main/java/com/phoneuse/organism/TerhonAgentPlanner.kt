package com.phoneuse.organism

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Opt-in first-party planner only. It never directly executes an action. */
object TerhonAgentPlanner {
    private const val URL = "https://terhon.com/api/app/agent/step"
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(75, TimeUnit.SECONDS).build()
    private fun prefs(c: Context) = c.getSharedPreferences("terhon_agent", Context.MODE_PRIVATE)
    fun enabled(c: Context) = prefs(c).getBoolean("allow_server", false)
    fun setEnabled(c: Context, enabled: Boolean) { prefs(c).edit().putBoolean("allow_server", enabled).apply() }
    suspend fun ask(c: Context, prompt: String): String = request(c,prompt,1)
    suspend fun askGeneral(c: Context, prompt: String): String = request(c,prompt,2)
    private suspend fun request(c: Context, prompt: String, protocol: Int): String = withContext(Dispatchers.IO) {
        check(enabled(c)) { "Server phone planning is disabled." }
        check(prompt.length in 1..1600)
        val session = TerhonAccount.sessionHeader(c) ?: error("Sign in to Terhon first.")
        val payload = JSONObject().put("protocol",protocol).put("prompt",prompt)
        val req = Request.Builder().url(URL).header("Cookie",session)
            .header("Origin","https://terhon.com")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { r ->
            when(r.code) {
                401,403 -> error("Account not authorized for server phone planning.")
                404 -> throw java.io.IOException("Server phone API is not deployed.")
                422, 429, 502, 503, 504 -> throw java.io.IOException("Server phone planner unavailable.")
            }
            check(r.isSuccessful) { "Server phone planner unavailable (HTTP ${r.code})." }
            val o = JSONObject(r.body.string())
            check(o.optInt("protocol") == protocol)
            o.getJSONObject("step").toString().also { check(it.length <= 3000) }
        }
    }
}
