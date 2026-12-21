package com.phoneuse.organism

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/** An explicit Agent task is handed to the paired PC. The phone never repeats its actions. */
internal object RemotePhoneJob {
    private val secret=KeystoreSecretBox("terhon_remote_phone_v1")
    private val http=OkHttpClient.Builder().connectTimeout(5,TimeUnit.SECONDS).callTimeout(10,TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build()
    @Synchronized private fun token(c:Context):String? {
        val prefs=c.getSharedPreferences("terhon_remote_phone",Context.MODE_PRIVATE)
        val f=File(c.filesDir,"terhon-remote-phone-pair.json")
        if(f.isFile && f.length() in 1..1024){
            val t=JSONObject(f.readText()).getString("token")
            require(t.length in 32..128 && t.all{it.isLetterOrDigit()||it=='-'||it=='_'})
            check(prefs.edit().putString("token",secret.seal(t)).commit())
            check(f.delete())
        }
        return prefs.getString("token",null)?.let{secret.open(it)}
    }
    fun supported(goal:String):Boolean {
        val s=goal.lowercase()
        return ("terhon" in s || "\u0442\u0435\u0440\u0445\u043e\u043d" in s) &&
            ("google" in s || "\u0433\u0443\u0433\u043b" in s) &&
            ("youtube" in s || "\u044e\u0442\u0443\u0431" in s) &&
            ("cyberpunk" in s || "\u043a\u0438\u0431\u0435\u0440\u043f\u0430\u043d\u043a" in s)
    }
    private suspend fun call(c:Context,path:String,body:JSONObject?=null):JSONObject=withContext(Dispatchers.IO){
        val t=token(c) ?: throw IOException("PC phone controller is not paired")
        val b=Request.Builder().url("http://127.0.0.1:18349"+path).header("Authorization","Bearer "+t)
        if(body!=null)b.post(body.toString().toRequestBody("application/json".toMediaType()))
        http.newCall(b.build()).execute().use{r->
            val result=JSONObject(r.body.string())
            if(!r.isSuccessful)throw IOException(result.optString("error","PC HTTP "+r.code))
            result
        }
    }
    data class Result(val status:String,val detail:String)
    suspend fun run(c:Context,goal:String,progress:(String)->Unit):Result {
        val id=UUID.randomUUID().toString().replace("-","")
        var attempted=false
        try{
            progress("Delegating to the PC visual agent")
            attempted=true
            val start=try{call(c,"/jobs",JSONObject().put("id",id).put("goal",goal))}
                catch(e:IOException){
                    // The submit response could have been lost. Query the same id; never submit again.
                    try{call(c,"/jobs/$id")}catch(_:IOException){throw e}
                }
            var state=start
            var last=""
            repeat(180){
                val status=state.optString("status")
                val detail=state.optString("detail")
                val line=state.optString("stage")+": "+detail
                if(line!=last){progress(line);last=line}
                if(status in setOf("done","blocked","review","cancelled"))return Result(status,detail)
                delay(2500)
                state=call(c,"/jobs/$id")
            }
            withContext(NonCancellable){runCatching{call(c,"/jobs/$id/cancel",JSONObject())}}
            return Result("review","Job timeout; stop requested. Check PC status.")
        }catch(e:CancellationException){
            if(attempted)withContext(NonCancellable){runCatching{call(c,"/jobs/$id/cancel",JSONObject())}}
            throw e
        }catch(e:Exception){
            if(attempted)withContext(NonCancellable){runCatching{call(c,"/jobs/$id/cancel",JSONObject())}}
            return Result("review","PC connection interrupted: "+(e.message?:"unknown")+"; stop requested, no local retry.")
        }
    }
}
