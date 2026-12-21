package com.phoneuse.organism

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Profile image only. Never forwards an account cookie or model credentials to Google. */
internal object ProfileAvatar {
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(5, TimeUnit.SECONDS).callTimeout(10, TimeUnit.SECONDS).build()
    fun allowed(raw: String?): String? {
        val u = raw?.toHttpUrlOrNull() ?: return null
        if(u.scheme != "https" || u.port != 443 || u.username.isNotEmpty() || u.password.isNotEmpty() ||
            u.fragment != null || !(u.host == "googleusercontent.com" || u.host.endsWith(".googleusercontent.com"))) return null
        return u.toString()
    }
    suspend fun load(raw: String?): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val url = allowed(raw) ?: return@withContext null
            http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful || r.body.contentLength() > 1048576L ||
                    r.body.contentType()?.type != "image") return@use null
                val stream = r.body.source()
                if (stream.request(1048577L)) return@use null
                val bytes = stream.readByteArray()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth !in 1..4096 || bounds.outHeight !in 1..4096) return@use null
                val opts = BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(bounds.outWidth,bounds.outHeight)/128) }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            }
        } catch(e: CancellationException) { throw e }
        catch(_: Exception) { null }
    }
}
