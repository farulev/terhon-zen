package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.TextFieldValue
import com.phoneuse.ui.chat.Composer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

/** Minimal Bot surface: goal, real job results, and connection controls only when needed. */
@Composable
fun BotPanel(modifier:Modifier=Modifier,onVoiceConversation:()->Unit={},onActivityChanged:(Boolean)->Unit={},integrationProvider:String?=null,onCloseIntegration:()->Unit={},swarmMode:Boolean=false,onWelcomeAction:(com.phoneuse.ui.chat.WelcomeAction)->Unit={},initialPrompt:String?=null,onPromptConsumed:()->Unit={}){
    if(integrationProvider!=null){
        LaunchedEffect(Unit){onActivityChanged(false)}
        IntegrationSetupCard(integrationProvider,onCloseIntegration,modifier)
        return
    }
    val palette=com.phoneuse.ui.theme.pu
    val c=LocalContext.current.applicationContext
    val uri=LocalUriHandler.current
    val scope=rememberCoroutineScope()
    var goal by remember(swarmMode){mutableStateOf(TextFieldValue(""))}
    val focus=remember{FocusRequester()}
    LaunchedEffect(initialPrompt){
        initialPrompt?.let{
            goal=TextFieldValue(it,androidx.compose.ui.text.TextRange(it.length))
            onPromptConsumed()
        }
    }
    var document by remember(swarmMode){mutableStateOf<JSONObject?>(null)}
    var fileError by remember{mutableStateOf("")}
    val picker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)scope.launch{
            try{
                val store=com.phoneuse.files.AttachmentStore(c)
                val mime=c.contentResolver.getType(uri).orEmpty()
                val imported=if(mime.startsWith("image/")){
                    val img=store.importImage(uri) ?: error("Cannot read image")
                    com.phoneuse.files.AttachmentStore.Result.Added(listOf(img))
                }else store.importDocument(uri)
                when(imported){
                    is com.phoneuse.files.AttachmentStore.Result.Refused->error(imported.message)
                    is com.phoneuse.files.AttachmentStore.Result.Added->{
                        try{
                            document=withContext(Dispatchers.IO){
                                val items=imported.attachments
                                val name=items.firstOrNull()?.name ?: "Image"
                                if(items.size==1&&items[0].kind==com.phoneuse.chat.AttachmentKind.TEXT){
                                    val text=items[0].text.orEmpty()
                                    require(text.isNotBlank()){"Empty text"}
                                    JSONObject().put("name",name.take(180)).put("text",text.take(6000))
                                }else{
                                    require(items.size in 1..3)
                                    val pages=org.json.JSONArray()
                                    for(item in items){
                                        val image=store.loadImage(item) ?: error("Image unavailable")
                                        require(image.base64.length<=900000){"Image is too large"}
                                        pages.put(JSONObject().put("name",(item.name ?: "Image").take(180)).put("jpeg",image.base64))
                                    }
                                    JSONObject().put("name",name.take(180)).put("images",pages)
                                }
                            }
                            fileError=imported.notice.orEmpty()
                        }finally{store.discard(imported.attachments)}
                    }
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){fileError=e.message?.take(160) ?: "Unable to read text file"}
        }
    }
    var online by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    var jobs by remember(swarmMode){mutableStateOf(emptyList<JSONObject>())}
    var pending by remember{mutableStateOf<String?>(null)}
    suspend fun refresh(){
        online=TextFailover.pairedAvailable(c)
        val ids=withContext(Dispatchers.IO){BotConnection.visibleIds(c).take(12)}
        val next=mutableListOf<JSONObject>()
        for(id in ids){
            val local=withContext(Dispatchers.IO){BotConnection.localResult(c,id)}
            if(local!=null){next+=local;continue}
            if(!online){jobs.firstOrNull{it.optString("id")==id}?.let{next+=it};continue}
            try{next+=BotConnection.request(c,"/jobs/$id")}
            catch(e:CancellationException){throw e}
            catch(_:Exception){/* stale submission is not a displayed result */}
        }
        jobs=next
    }
    fun perform(block:suspend ()->Unit){
        if(busy)return
        busy=true;error=""
        scope.launch{
            try{block();refresh()}
            catch(e:CancellationException){throw e}
            catch(e:Exception){error=if(pending!=null)"Waiting for connection" else (e.message?.take(160) ?: "Bot unavailable")}
            finally{busy=false}
        }
    }
    LaunchedEffect(swarmMode){
        while(true){
            if(!busy){
                try{
                    refresh()
                    val id=pending ?: withContext(Dispatchers.IO){BotConnection.pendingId(c)}
                    if(online && id!=null && !busy){
                        busy=true
                        pending=id
                        try{
                            BotConnection.submit(c,id)
                            pending=null
                            goal=TextFieldValue("")
                            document=null
                            error=""
                            refresh()
                        }finally{busy=false}
                    }
                }
                catch(e:CancellationException){throw e}
                catch(_:Exception){online=false}
            }
            delay(4000)
        }
    }
    val working=busy||pending!=null||jobs.any{it.optString("status") in setOf("queued","running")}
    LaunchedEffect(working){onActivityChanged(working)}
    DisposableEffect(Unit){onDispose{onActivityChanged(false)}}
    Column(modifier.fillMaxSize(),
        verticalArrangement=Arrangement.spacedBy(8.dp)){
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(bottom=8.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(jobs.none{it.optString("goal").startsWith("SWARM: ")==swarmMode})item("organism-home"){
                com.phoneuse.ui.chat.WelcomeHero(phase=if(working)"Working" else "Idle")
            }
            items(jobs.filter{it.optString("goal").startsWith("SWARM: ")==swarmMode}.reversed(),key={it.optString("id")}){job->
                Column(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(job.optString("goal").removePrefix("SWARM: "),style=MaterialTheme.typography.titleSmall)
                val result=job.optJSONObject("result") ?: JSONObject()
                when(job.optString("status")){
                    "queued","running"->Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        com.phoneuse.ui.voice.HeartbeatLogo("Working",modifier=Modifier.size(42.dp))
                        Text(if(job.optString("status")=="queued")"Queued" else "Working",style=MaterialTheme.typography.bodyMedium)
                    }
                    "done","review"->{
                        val summary=result.optString("summary")
                        if(result.optJSONObject("image")!=null)GeneratedImageResult(job.optString("id"),job)
                        else if(summary.isNotBlank())Text(summary)
                        val sources=result.optJSONArray("sources")
                        for(i in 0 until minOf(sources?.length() ?: 0,8)){
                            val source=sources?.optJSONObject(i) ?: continue
                            val url=source.optString("url")
                            TextButton(onClick={if(url.startsWith("https://")||url.startsWith("http://"))runCatching{uri.openUri(url)}}){
                                Text("["+(i+1)+"] "+source.optString("title").ifBlank{url})
                            }
                            if(summary.isBlank())Text(source.optString("snippet"),style=MaterialTheme.typography.bodySmall)
                        }
                    }
                    "blocked"->Text(result.optString("error","Task interrupted"),color=MaterialTheme.colorScheme.error)
                    else->Text(job.optString("status"))
                }
                }
            }
        }
        Column(
            Modifier.fillMaxWidth()

                .padding(start=12.dp,end=12.dp,top=8.dp,bottom=12.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)
        ){
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        if(fileError.isNotBlank())Text(fileError,color=MaterialTheme.colorScheme.error)
        document?.let{file->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Text(file.optString("name"),modifier=Modifier.weight(1f))
                TextButton(onClick={if(pending==null)document=null}){Text("Remove")}
            }
        }
        if(!working&&goal.text.isBlank()&&document==null){
            com.phoneuse.ui.chat.WelcomeActions(onAction=onWelcomeAction)
        }
        Composer(
            conversationId=null,
            value=goal,
            onValueChange={if(it.text.length<=600)goal=it},
            onAppendSpeech={val text=(goal.text+" "+it).trim().take(600);goal=TextFieldValue(text,androidx.compose.ui.text.TextRange(text.length))},
            placeholder=if(swarmMode)"Research with Swarm" else "Bot",
            running=false,
            showMic=pending==null,
            onVoiceConversation=null,
            onAttach=if(swarmMode)null else {{if(!busy&&pending==null)picker.launch(arrayOf("text/*","application/json","application/xml","application/pdf","image/*"))}},
            hasAttachments=document!=null,
            onSend={
                if(!busy&&(goal.text.isNotBlank()||document!=null)&&pending==null){
                    if(Regex("""^@terhoncommander(?:\s|$)""",RegexOption.IGNORE_CASE).containsMatchIn(goal.text.trim())){com.phoneuse.ui.chat.TerhonNav.open("commander_session:"+goal.text.trim());goal=TextFieldValue("");return@Composer}
                    val g=if(swarmMode)"SWARM: "+goal.text.trim().take(590) else goal.text.trim().ifBlank{"Summarize the attached file"}
                    val doc=if(swarmMode)null else document
                    perform{
                        val id=UUID.randomUUID().toString().replace("-","")
                        val reachable=TextFailover.pairedAvailable(c,explicitImage=doc==null&&GeneratedImages.isRequest(g))
                        withContext(Dispatchers.IO){BotConnection.addJob(c,id,g,doc)}
                        if(swarmMode&&com.phoneuse.ui.chat.CommanderConnection.matches(g)){
                            BotConnection.localCommander(c,id,g)
                        }else if(reachable||swarmMode){
                            pending=id
                            BotConnection.submit(c,id)
                            pending=null
                        }else BotConnection.localText(c,id,g,doc)
                        goal=TextFieldValue("")
                        document=null
                    }
                }
            },
            onStop={},
            focusRequester=focus,
            sendEnabled=!busy&&pending==null
        )
        }
    }
}
