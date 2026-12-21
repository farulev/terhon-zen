package com.phoneuse.organism

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** The server supplies structured data, not arbitrary phone commands. */
@Serializable
internal data class BotHandoff(
    val jobId:String, val kind:String, val query:String="", val recipient:String="", val message:String=""
){
    fun valid():Boolean {
        if(!Regex("[0-9a-f]{32}").matches(jobId))return false
        return when(kind){
            "search_public" -> query.length in 1..200 && query.none(Char::isISOControl) && recipient.isEmpty() && message.isEmpty()
            "whatsapp_draft" -> query.isEmpty() && Regex("""\+[1-9][0-9]{6,14}""").matches(recipient) &&
                message.length in 1..120 && message.none(Char::isISOControl)
            else -> false
        }
    }
    fun encode():String {
        require(valid())
        return (PREFIX+Json.encodeToString(serializer(),this)).also{require(it.length<=380)}
    }
    fun queueId()="bot_"+jobId+"_"+kind
    fun label()=if(kind=="search_public")"Bot: review public search - "+query else "Bot: prepare WhatsApp draft"
    companion object{
        private const val PREFIX="Bot handoff: "
        fun parse(text:String):BotHandoff? {
            if(!text.startsWith(PREFIX))return null
            return runCatching{Json.decodeFromString(serializer(),text.removePrefix(PREFIX))}.getOrNull()?.takeIf{it.valid()}
        }
        fun isHandoff(text:String)=text.startsWith(PREFIX)
    }
}

internal object BotConnection {
    data class Config(val endpoint:String,val token:String)
    private val secret=KeystoreSecretBox("terhon_bot_connection_v1")
    private fun prefs(c:Context)=c.getSharedPreferences("terhon_bot",Context.MODE_PRIVATE)
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(6,TimeUnit.SECONDS).callTimeout(15,TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
    fun endpoint(raw:String):String? {
        val u=raw.trim().toHttpUrlOrNull() ?: return null
        if(u.username.isNotEmpty()||u.password.isNotEmpty()||u.query!=null||u.fragment!=null||u.encodedPath!="/")return null
        if(!(u.scheme=="http"&&u.host=="127.0.0.1"&&u.port==18341) &&
           !(u.scheme=="https"&&u.host.endsWith(".ts.net")))return null
        return u.toString().trimEnd('/')
    }
    @Synchronized fun save(c:Context,url:String,token:String){
        val dest=endpoint(url) ?: error("Use the USB loopback or a private Tailscale HTTPS endpoint.")
        require(token.length in 24..256 && token.all{it.code in 33..126})
        val data=JSONObject().put("endpoint",dest).put("token",token).toString()
        check(prefs(c).edit().putString("config",secret.seal(data)).commit())
    }
    @Synchronized fun config(c:Context):Config?=runCatching {
        val f=File(c.filesDir,"terhon-bot-pair.json")
        if(f.isFile && f.length() in 1..4096){
            val j=JSONObject(f.readText())
            save(c,j.getString("endpoint"),j.getString("token"))
            check(f.delete())
        }
        val raw=prefs(c).getString("config",null) ?: return@runCatching null
        val j=JSONObject(checkNotNull(secret.open(raw)))
        Config(checkNotNull(endpoint(j.getString("endpoint"))),j.getString("token"))
    }.getOrNull()
    private val visualHttp=http.newBuilder().callTimeout(190,TimeUnit.SECONDS).build()
    // USB loopback is a private direct connection, not an Internet proxy destination.
    private val loopbackHttp=http.newBuilder().proxy(java.net.Proxy.NO_PROXY).build()
    private val loopbackVisual=visualHttp.newBuilder().proxy(java.net.Proxy.NO_PROXY).build()
    private fun client(cfg:Config,long:Boolean=false)=if(cfg.endpoint=="http://127.0.0.1:18341"){
        if(long)loopbackVisual else loopbackHttp
    }else if(long)visualHttp else http
    suspend fun vision(c:Context,prompt:String,image:String):String=withContext(Dispatchers.IO){
        require(prompt.length in 1..3000 && image.length in 1..2700000)
        val cfg=config(c) ?: throw IOException("Vision server is not paired")
        val body=JSONObject().put("prompt",prompt).put("image",image)
        val req=Request.Builder().url(cfg.endpoint+"/vision").header("Authorization","Bearer "+cfg.token)
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        client(cfg,true).newCall(req).execute().use{r->
            if(!r.isSuccessful)throw IOException("Vision HTTP "+r.code)
            val action=JSONObject(r.body.string()).getJSONObject("action").toString()
            require(action.length in 1..3000)
            action
        }
    }
    suspend fun text(c:Context,prompt:String,planning:Boolean):String=withContext(Dispatchers.IO){
        require(prompt.length in 1..3000)
        val cfg=config(c) ?: throw IOException("Server not paired")
        val path=if(planning)"/plan" else "/chat"
        val req=Request.Builder().url(cfg.endpoint+path).header("Authorization","Bearer "+cfg.token)
            .post(JSONObject().put("prompt",prompt).toString().toRequestBody("application/json".toMediaType())).build()
        client(cfg,true).newCall(req).execute().use{r->
            if(!r.isSuccessful)throw IOException("Server HTTP "+r.code)
            val j=JSONObject(r.body.string())
            val result=if(planning)j.getJSONObject("action").toString() else j.getString("text")
            require(result.length in 1..8000)
            result
        }
    }
    suspend fun syncRequest(c:Context,path:String,body:JSONObject?=null):JSONObject=withContext(Dispatchers.IO){
        require(Regex("/sync/[0-9a-f]{64}(/[0-9a-f]{32})?").matches(path))
        val cfg=config(c) ?: throw IOException("Server not paired")
        val b=Request.Builder().url(cfg.endpoint+path).header("Authorization","Bearer "+cfg.token)
        if(body!=null)b.post(body.toString().toRequestBody("application/json".toMediaType()))
        client(cfg,true).newCall(b.build()).execute().use{r->
            if(!r.isSuccessful)throw IOException("Sync HTTP "+r.code)
            val text=r.body.string()
            require(text.length<=5500000)
            JSONObject(text)
        }
    }
    suspend fun request(c:Context,path:String,body:JSONObject?=null):JSONObject=withContext(Dispatchers.IO){
        require(path=="/health"||path=="/integrations"||path=="/jobs"||Regex("/jobs/[0-9a-f]{32}(/handoff|/upload|/image/[0-9]{1,8})?").matches(path))
        val cfg=config(c) ?: throw IOException("Bot is not paired")
        val b=Request.Builder().url(cfg.endpoint+path).header("Authorization","Bearer "+cfg.token)
        if(body!=null)b.post(body.toString().toRequestBody("application/json".toMediaType()))
        client(cfg).newCall(b.build()).execute().use{r->
            if(!r.isSuccessful)throw IOException("Bot HTTP "+r.code)
            val text=r.body.string()
            require(text.length<=100000)
            JSONObject(text)
        }
    }
    private val _session= kotlinx.coroutines.flow.MutableStateFlow(0)
    val session:kotlinx.coroutines.flow.StateFlow<Int> = _session
    @Synchronized fun newSession(c:Context){
        check(prefs(c).edit().putString("hidden_ids",ids(c).joinToString(",")).commit())
        _session.value++
    }
    @Synchronized fun visibleIds(c:Context):List<String>{
        val hidden=prefs(c).getString("hidden_ids","").orEmpty().split(',').toSet()
        return ids(c).filterNot{it in hidden}
    }
    @Synchronized fun ids(c:Context):List<String> =
        prefs(c).getString("ids","").orEmpty().split(',').filter{Regex("[0-9a-f]{32}").matches(it)}
    @Synchronized fun addJob(c:Context,id:String,goal:String,document:JSONObject?=null){
        require(Regex("[0-9a-f]{32}").matches(id)&&goal.length in 1..600)
        val data=secret.seal(goal)
        val edit=prefs(c).edit().putString("goal_$id",data).putString("ids",(listOf(id)+ids(c)).distinct().take(30).joinToString(","))
        if(document!=null){
            val dir=File(c.filesDir,"bot-docs").apply{mkdirs()}
            val target=File(dir,id)
            val temp=File(dir,id+".tmp")
            temp.writeText(secret.seal(document.toString()))
            check(temp.renameTo(target))
            edit.putBoolean("file_$id",true)
        }
        edit.putBoolean("unsent_$id",true)
        check(edit.commit())
    }
    fun localResult(c:Context,id:String):JSONObject?=runCatching{
        val value=prefs(c).getString("local_result_$id",null) ?: return@runCatching null
        JSONObject(checkNotNull(secret.open(value)))
    }.getOrNull()
    suspend fun localText(c:Context,id:String,g:String,document:JSONObject?){
        // Commit locally before inference so a fallback job cannot later be submitted to the server.
        fun store(status:String,summary:String){
            val result=JSONObject().put("id",id).put("goal",g).put("status",status)
                .put("result",JSONObject().put("summary",summary).put("error",summary))
            check(prefs(c).edit().remove("unsent_$id").putString("local_result_$id",secret.seal(result.toString())).commit())
        }
        store("running","")
        try{
            val answer=if(document==null&&GeneratedImages.isRequest(g)) "Image generation requires a reachable Terhon image gateway. No image was generated." else if(document!=null) "File analysis requires the private server."
                else TextFailover.answer(c,-System.currentTimeMillis(),g)
            store("done",answer)
        }catch(e:kotlinx.coroutines.CancellationException){store("blocked","Text fallback interrupted. No server job was sent.");throw e}
        catch(_:Exception){store("blocked","Text fallback unavailable. No server job was sent.")}
    }
    suspend fun localCommander(c:Context,id:String,g:String){
        fun store(status:String,summary:String){
            val result=JSONObject().put("id",id).put("goal",g).put("status",status)
                .put("result",JSONObject().put("summary",summary).put("error",if(status=="blocked")summary else ""))
            check(prefs(c).edit().remove("unsent_$id").putString("local_result_$id",secret.seal(result.toString())).commit())
        }
        store("running","")
        try{
            val cfg=com.phoneuse.ui.chat.CommanderConnection.config(c)?:error("Pair Commander in the side menu first.")
            val r=withContext(Dispatchers.IO){val ep=com.phoneuse.ui.chat.CommanderConnection.reachableEndpoint(cfg);com.phoneuse.ui.chat.CommanderConnection.request(ep,cfg.token,"/swarm",JSONObject().put("prompt",g).put("request_id",id))}
            if(!r.optBoolean("handled"))error("No safe automatic Commander action identified; use @commander with exact tool arguments.")
            store(if(r.optBoolean("ok"))"done" else "blocked",r.optString("text").take(65000))
        }catch(e:kotlinx.coroutines.CancellationException){store("blocked","Commander interrupted; check result before retrying.");throw e}
        catch(e:Exception){store("blocked",e.message?:"Commander unavailable; no automatic retry.")}
    }
    fun pendingId(c:Context):String?=visibleIds(c).firstOrNull{prefs(c).getBoolean("unsent_$it",false)}
    fun goal(c:Context,id:String)=prefs(c).getString("goal_$id",null)?.let{secret.open(it)}.orEmpty()
    suspend fun submit(c:Context,id:String):JSONObject {
        val body=JSONObject().put("goal",goal(c,id)).put("request_id",id)
        val file=File(File(c.filesDir,"bot-docs"),id)
        val uploaded=prefs(c).getBoolean("file_$id",false)
        if(uploaded){
            val raw=withContext(Dispatchers.IO){checkNotNull(secret.open(file.readText())).toByteArray(Charsets.UTF_8)}
            val sha=java.security.MessageDigest.getInstance("SHA-256").digest(raw).joinToString(""){"%02x".format(it)}
            val path="/jobs/$id/upload"
            val state=request(c,path)
            var offset=state.optInt("offset",0)
            require(offset in 0..raw.size && (offset==0 || state.optString("sha256")==sha))
            while(offset<raw.size){
                val end=minOf(raw.size,offset+49152)
                val chunk=java.util.Base64.getEncoder().encodeToString(raw.copyOfRange(offset,end))
                val result=request(c,path,JSONObject().put("offset",offset).put("size",raw.size).put("sha256",sha).put("chunk",chunk))
                val next=result.getInt("offset")
                require(next in (offset+1)..raw.size)
                offset=next
            }
            body.put("upload_sha256",sha)
        }else prefs(c).getString("doc_$id",null)?.let{body.put("document",JSONObject(checkNotNull(secret.open(it))))}
        val result=request(c,"/jobs",body)
        check(prefs(c).edit().remove("unsent_$id").commit())
        if(uploaded)withContext(Dispatchers.IO){
            // Keep the encrypted original for idempotent retry; bounded by job history.
            val keep=ids(c).toSet()
            file.parentFile?.listFiles()?.filter{it.name !in keep && it.isFile}?.forEach{it.delete()}
        }
        return result
    }
    suspend fun handoff(c:Context,id:String):BotHandoff {
        val j=request(c,"/jobs/$id/handoff",JSONObject())
        val action=BotHandoff(j.getString("job_id"),j.getString("kind"),j.getString("query"))
        require(action.jobId==id && action.kind=="search_public" && action.valid())
        return action
    }
}
