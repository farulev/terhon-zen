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

/** First-party text chat. No screen data, device tools, attachments or local memory are sent. */
object TerhonServerChat {
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).connectTimeout(6, TimeUnit.SECONDS).callTimeout(45, TimeUnit.SECONDS).build()
    private val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    suspend fun ask(context: Context, localId: Long, prompt: String): String = withContext(Dispatchers.IO) {
        val cookie = TerhonAccount.sessionHeader(context) ?: error("No Terhon session")
        val prefs = context.getSharedPreferences("terhon_server_chats", Context.MODE_PRIVATE)
        val key = "chat_$localId"
        val body = JSONObject().put("message", prompt.take(8000)).put("mode", "fast")
        prefs.getString(key, null)?.takeIf { uuid.matches(it) }?.let { body.put("conversationId", it) }
        val req = Request.Builder().url("https://terhon.com/api/chat")
            .header("Cookie", cookie).header("Origin", "https://terhon.com")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { r ->
            when (r.code) {
                401 -> error("Terhon session expired. Sign in again.")
                403 -> error("Review current account terms on terhon.com.")
                409, 429 -> error("Server quota or rate limit reached.")
            }
            check(r.isSuccessful) { "Terhon server HTTP ${r.code}" }
            val result = StringBuilder()
            var done = false
            val stream = r.body.source()
            while (!stream.exhausted()) {
                val line = stream.readUtf8Line() ?: break
                if (line.isBlank()) continue
                val event = JSONObject(line)
                when (event.optString("t")) {
                    "meta" -> event.optString("conversationId").takeIf { uuid.matches(it) }?.let {
                        prefs.edit().putString(key, it).apply()
                    }
                    "d" -> {
                        result.append(event.optString("v"))
                        check(result.length <= 100_000) { "Response too long" }
                    }
                    "error" -> error("Terhon server could not complete the answer.")
                    "done" -> { check(!event.optBoolean("partial")) { "Server response incomplete." }; done = true; break }
                }
            }
            check(done && result.isNotBlank()) { "Server returned no complete answer." }
            result.toString()
        }
    }
}
