package com.phoneuse.organism

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

internal object GeneratedImages {
    const val PREFIX="TERHON_IMAGE_V1:"
    private val imageRules=listOf(
        Regex("""^(?:please\s+|пожалуйста[,\s]+)?(?:generate|create|draw|render|make)\s+(?:me\s+)?(?:(?:an?|the)\s+)?(?:image|picture|photo|illustration|artwork|drawing|poster|wallpaper|portrait|logo|sketch|painting)\b""",RegexOption.IGNORE_CASE),
        Regex("""^(?:пожалуйста[,\s]+)?(?:сгенерируй|создай|нарисуй|сделай|генерируй)\s+(?:мне\s+)?(?:картинк|изображен|фото|иллюстрац|рисунок|арт|постер|обложк|портрет|логотип)""",RegexOption.IGNORE_CASE),
        Regex("""^(?:please\s+)?(?:draw|paint|illustrate|sketch|render)\s+(?!a?\s*(?:conclusion|conclusions|comparison|inference|attention|parallel|distinction|text|code|table|chart|graph|diagram|equation|numbers?)\b)\S""",RegexOption.IGNORE_CASE),
        Regex("""^(?:пожалуйста[,\s]+)?(?:нарисуй|изобрази)\s+\S""",RegexOption.IGNORE_CASE),
        Regex("""^(?:please\s+)?(?:generate|create|draw|render|make|paint|сгенерируй|создай|нарисуй)\s+.+\b(?:flux|stable diffusion)\b""",RegexOption.IGNORE_CASE),
        Regex("""^(?:use|using|используй)\s+(?:flux|stable diffusion)\b.+""",RegexOption.IGNORE_CASE),
        Regex("""^(?:(?:chat|agent|bot)\s*:\s*)?(?:please\s+|пожалуйста[,\s]+)?generate\s+(?:me\s+)?(?:(?:an?|the)\s+)?(?!(?:[\w-]+\s+){0,3}(?:code|script|program|software|algorithm|function|query|sql|html|css|json|xml|yaml|csv|regex|text|story|poem|song|lyrics|music|audio|sound|video|essay|article|report|letter|email|message|reply|summary|plan|schedule|list|table|spreadsheet|document|pdf|password|token|key|number|numbers|uuid|hash|dataset|data|equation|formula|solution|test|tests|quiz|questions|answer|answers|ideas|names|title|titles|chart|graph|diagram|model weights|3d model|stl|obj|step file)\b)\S""",RegexOption.IGNORE_CASE),
        Regex("""^(?:(?:chat|agent|bot)\s*:\s*)?(?:please\s+|пожалуйста[,\s]+)?(?:сгенерируй|генерируй)\s+(?:мне\s+)?(?!(?:[\w-]+\s+){0,3}(?:код|скрипт|программ|текст|письмо|сообщение|отч[её]т|статью|стих|песню|музыку|аудио|видео|таблицу|список|пароль|числ|ключ|данные|формулу|документ|план|расписание|вопрос|тест|ответ|названи|график|диаграмм))\S""",RegexOption.IGNORE_CASE)
    )
    fun isRequest(text:String):Boolean {
        val clean=text.trim().replaceFirst(Regex("""^(?:chat|agent|bot)\s*:\s*""",RegexOption.IGNORE_CASE),"")
        return imageRules.any{it.containsMatchIn(clean)}
    }
    private val secret=com.phoneuse.security.KeystoreSecretBox("terhon_image_request_v1")
    private fun prefs(c:Context)=c.getSharedPreferences("terhon_image_requests",Context.MODE_PRIVATE)
    fun saveRequest(c:Context,id:String,goal:String){
        require(Regex("[0-9a-f]{32}").matches(id)&&goal.length in 1..600)
        check(prefs(c).edit().putString(id,secret.seal(goal)).commit())
    }
    suspend fun ensureSubmitted(c:Context,id:String){
        val goal=withContext(Dispatchers.IO){prefs(c).getString(id,null)?.let{secret.open(it)}} ?: return
        BotConnection.request(c,"/jobs",JSONObject().put("goal",goal).put("request_id",id))
        check(prefs(c).edit().remove(id).commit())
    }
    fun id(text:String):String?=text.removePrefix(PREFIX).takeIf{text.startsWith(PREFIX)&&Regex("[0-9a-f]{32}").matches(it)}
    suspend fun download(c:Context,id:String,meta:JSONObject):File=withContext(Dispatchers.IO){
        require(Regex("[0-9a-f]{32}").matches(id))
        val size=meta.getInt("size")
        val sha=meta.getString("sha256")
        require(size in 1..4000000&&Regex("[0-9a-f]{64}").matches(sha))
        val dir=File(c.filesDir,"generated-images").apply{mkdirs()}
        val done=File(dir,id+".jpg")
        val part=File(dir,id+"-"+sha+".part")
        fun valid(f:File):Boolean=f.isFile&&f.length()==size.toLong()&&MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString(""){"%02x".format(it)}==sha
        if(valid(done))return@withContext done
        if(part.length()>size)part.delete()
        RandomAccessFile(part,"rw").use{out->
            var offset=out.length().toInt()
            while(offset<size){
                val data=BotConnection.request(c,"/jobs/$id/image/$offset")
                require(data.getInt("offset")==offset)
                val bytes=java.util.Base64.getDecoder().decode(data.getString("chunk"))
                require(bytes.size in 1..49152 && offset+bytes.size<=size && data.getInt("next")==offset+bytes.size)
                out.seek(offset.toLong());out.write(bytes);out.fd.sync()
                offset+=bytes.size
            }
        }
        if(!valid(part)){part.delete();error("Image checksum mismatch")}
        done.delete()
        check(part.renameTo(done))
        done
    }
}
@Composable
internal fun GeneratedImageResult(id:String,initial:JSONObject?=null){
    val c=LocalContext.current.applicationContext
    var image by remember(id){mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)}
    var label by remember(id){mutableStateOf("Generating image...")}
    var retry by remember(id){mutableIntStateOf(0)}
    var error by remember(id){mutableStateOf(false)}
    LaunchedEffect(id,retry){
        error=false
        var attempts=0
        while(image==null){
            try{
                if(initial==null)GeneratedImages.ensureSubmitted(c,id)
                val job=initial ?: BotConnection.request(c,"/jobs/$id")
                val result=job.optJSONObject("result") ?: JSONObject()
                when(job.optString("status")){
                    "done"->{
                        val meta=result.optJSONObject("image")
                        if(meta==null){label=result.optString("summary","No image returned");break}
                        val f=GeneratedImages.download(c,id,meta)
                        image=withContext(Dispatchers.IO){BitmapFactory.decodeFile(f.path)?.asImageBitmap() ?: error("Invalid image")}
                        label="";break
                    }
                    "blocked","review"->{label=result.optString("error",result.optString("summary","Image unavailable"));break}
                    else->{label="Generating image...";delay(2500)}
                }
                attempts=0
            }catch(e:CancellationException){throw e}
            catch(e:Exception){
                attempts++
                val reason=when(e){
                    is java.net.ConnectException -> "Cannot connect to image gateway"
                    is java.net.SocketTimeoutException -> "Image gateway timeout"
                    is java.net.UnknownHostException -> "Image gateway address unavailable"
                    is javax.net.ssl.SSLException -> "Secure image connection failed"
                    else -> e.message?.takeIf{it.matches(Regex("Bot HTTP [0-9]{3}|Bot is not paired"))} ?: e.javaClass.simpleName
                }
                android.util.Log.w("TerhonImage","Image request failed: "+reason)
                label=reason+". Retry to resume."
                if(attempts>=4){error=true;break}
                delay(3000)
            }
        }
    }
    image?.let{Image(it,"Generated image",Modifier.fillMaxWidth().heightIn(max=480.dp),contentScale=ContentScale.Fit)}
    if(label.isNotBlank())Text(label,style=MaterialTheme.typography.bodyMedium)
    if(error)TextButton(onClick={retry++}){Text("Retry image request")}
    if(image==null&&!error&&label=="Generating image...")Box(Modifier.fillMaxWidth().padding(12.dp),contentAlignment=androidx.compose.ui.Alignment.Center){com.phoneuse.ui.voice.HeartbeatLogo("Generating",modifier=Modifier.size(112.dp))}
}
