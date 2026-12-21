package com.phoneuse.organism

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Local USB companion: each phone receives only its own session credential. */
internal object MirrorConnection {
    private val secret=KeystoreSecretBox("terhon_mirror_v1")
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .proxy(java.net.Proxy.NO_PROXY).connectTimeout(3,TimeUnit.SECONDS).callTimeout(10,TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
    @Synchronized private fun token(c:Context):String? {
        val p=c.getSharedPreferences("terhon_mirror",Context.MODE_PRIVATE)
        val f=File(c.filesDir,"terhon-mirror-pair.json")
        if(f.isFile && f.length() in 1..1024){
            val t=JSONObject(f.readText()).getString("token")
            require(t.length in 32..128 && t.all{it.isLetterOrDigit()||it=='-'||it=='_'})
            check(p.edit().putString("token",secret.seal(t)).commit())
            check(f.delete())
        }
        return p.getString("token",null)?.let{secret.open(it)}
    }
    suspend fun request(c:Context,command:String="status"):JSONObject=withContext(Dispatchers.IO){
        require(command in setOf("status","start","stop"))
        val t=token(c) ?: throw IOException("Mirror not paired")
        val b=Request.Builder().url("http://127.0.0.1:18348/"+command).header("Authorization","Bearer "+t)
        if(command!="status")b.post(ByteArray(0).toRequestBody(null))
        http.newCall(b.build()).execute().use{r->
            if(!r.isSuccessful)throw IOException("Mirror HTTP "+r.code)
            JSONObject(r.body.string())
        }
    }
}
