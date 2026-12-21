package com.phoneuse.organism

import android.content.Context
import com.phoneuse.app.AppGraph
import com.phoneuse.app.AuthMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/** Only explicitly typed text. Never send phone observations, tools, attachments or credentials to a model. */
internal object TextFailover {
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(6,TimeUnit.SECONDS).callTimeout(35,TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
    /** The "download an offline Wikipedia" offer is made once per app run, not under every answer. */
    @Volatile private var zimHinted=false
    private const val INSTRUCTION="You are Terhon. Reply in the user's language. You are in text-only mode. You cannot browse, generate images, access apps or execute any actions. Never claim that a task was executed. When asked for an action, explain the limitation and provide useful instructions or a draft."
    suspend fun pairedAvailable(c:Context,explicitImage:Boolean=false):Boolean {
        if((!explicitImage&&OfflineModels.preferOffline(c))||BotConnection.config(c)==null)return false
        return try{BotConnection.request(c,"/health").optString("status")=="ok"}
        catch(e:CancellationException){throw e}
        catch(_:Exception){false}
    }
    private suspend fun gemini(c:Context,text:String):String=withContext(Dispatchers.IO){
        val key=AppGraph.settings.providerKey(AuthMode.GEMINI).first().trim()
        require(key.isNotBlank()){"Gemini fallback key not configured"}
        val payload=JSONObject().put("systemInstruction",JSONObject().put("parts",JSONArray().put(JSONObject().put("text",INSTRUCTION))))
            .put("contents",JSONArray().put(JSONObject().put("role","user").put("parts",JSONArray().put(JSONObject().put("text",text)))))
            .put("generationConfig",JSONObject().put("maxOutputTokens",700))
        val req=Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite:generateContent")
            .header("x-goog-api-key",key).post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use{r->
            check(r.isSuccessful){"Gemini text unavailable (HTTP "+r.code+")"}
            val j=JSONObject(r.body.string())
            val parts=j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: error("No text response")
            val result=buildString{for(i in 0 until parts.length()){val p=parts.optJSONObject(i)?:continue;if(!p.optBoolean("thought"))append(p.optString("text"))}}.trim()
            require(result.isNotBlank()&&result.length<=16000)
            result
        }
    }
    suspend fun answer(c:Context,id:Long,text:String,tryRemote:Boolean=true):String {
        val offline=OfflineModels
        suspend fun local():String {
            if(!offline.ready(c)) {
                offline.importStaged(c)
                if(!offline.ready(c))offline.status(c)
            }
            // alpha113: offline knowledge. Without internet the question is first searched in the local Kiwix
            // ZIM archives (Wikipedia, WikiMed); the excerpt grounds the small model, or is shown as is without one.
            val knowledge=try{KiwixLibrary.contextFor(c,text,900)}catch(e:CancellationException){throw e}catch(_:Throwable){""}
            val noZim=!KiwixLibrary.hasAny(c)
            val zimHint="\n\nTip: download an offline Wikipedia in Settings > Offline knowledge (Kiwix) while online, and I can look things up without internet."
            if(!offline.ready(c)){
                if(knowledge.isNotBlank())return "Offline Wikipedia (Kiwix), no internet:\n\n"+knowledge
                return "Offline model not downloaded. Download it in Settings while online."+if(noZim)zimHint else ""
            }
            val prompt=if(knowledge.isNotBlank())
                INSTRUCTION.take(300)+"\nOffline encyclopedia excerpt (use it if relevant, say it comes from offline Wikipedia):\n"+knowledge.take(900)+"\nUser: "+text.take(400)
            else INSTRUCTION.take(400)+"\nUser: "+text.take(1100)
            return try{offline.ask(c,prompt.take(1600))+(if(noZim&&!offline.internetAvailable(c)&&!zimHinted){zimHinted=true;zimHint}else "")}
            catch(e:CancellationException){throw e}
            catch(_:Exception){if(knowledge.isNotBlank())"Offline Wikipedia (Kiwix):\n\n"+knowledge else "Offline model could not answer. Check the installed model."}
            catch(_:UnsatisfiedLinkError){if(knowledge.isNotBlank())"Offline Wikipedia (Kiwix):\n\n"+knowledge else "Offline inference is unavailable on this device."}
        }
        // No network access at all while offline, including configured USB peers.
        if(offline.preferOffline(c))return local()
        if(tryRemote){
            if(TerhonAccount.sessionHeader(c)!=null)try{
                return TerhonServerChat.ask(c,id,(INSTRUCTION+"\nUser: "+text).take(8000))
            }catch(e:CancellationException){throw e}catch(_:Exception){}
            if(pairedAvailable(c))try{
                return BotConnection.text(c,(INSTRUCTION+"\nUser: "+text).take(3000),false)
            }catch(e:CancellationException){throw e}catch(_:Exception){}
            if(LaptopPlanner.configured(c))try{
                return LaptopPlanner.chat(c,(INSTRUCTION+"\nUser: "+text).take(1600))
            }catch(e:CancellationException){throw e}catch(_:Exception){}
        }
        if(!offline.preferOffline(c))try{return gemini(c,text.take(8000))}
        catch(e:CancellationException){throw e}catch(_:Exception){}
        if(offline.ready(c)||offline.preferOffline(c))return local()
        return "Text service unavailable. Connect to Terhon, configure your own Gemini key, or download the offline model."
    }
}
