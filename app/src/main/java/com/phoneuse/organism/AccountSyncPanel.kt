package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun AccountSyncPanel(){
    val c=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    val account by TerhonAccount.status.collectAsState()
    val status by AccountSync.status.collectAsState()
    var enabled by remember{mutableStateOf(false)}
    var passphrase by remember{mutableStateOf("")}
    var confirmed by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    var devices by remember{mutableStateOf(JSONArray())}
    var selected by remember{mutableStateOf<String?>(null)}
    var snapshot by remember{mutableStateOf<JSONObject?>(null)}
    var chatIndex by remember{mutableStateOf(-1)}
    var apply by remember{mutableStateOf(false)}
    LaunchedEffect(account.accountId,account.signedIn){
        enabled=AccountSync.enabled(c)
        snapshot=null;selected=null;devices=JSONArray()
    }
    fun perform(block:suspend ()->Unit){
        if(busy)return
        scope.launch{
            busy=true;error=""
            try{block()}
            catch(e:CancellationException){throw e}
            catch(e:Exception){error=e.message?.take(160) ?: "Sync operation failed"}
            finally{busy=false}
        }
    }
    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Account sync",style=MaterialTheme.typography.titleMedium)
        Text(if(enabled)status else "Not enabled on this device")
        if(!account.signedIn)Text("Sign in to the same Terhon account on each device.")
        else if(!enabled){
            Text("Pair your private server, then use the same separate sync passphrase on each device. Keep it safe. It cannot be recovered.")
            Text("This publishes encrypted snapshots of eligible local text chats, confirmed memories and selected settings. Review local history before enabling. Do not use your account password.")
            OutlinedTextField(passphrase,{passphrase=it.take(256)},label={Text("Sync passphrase (16+ characters)")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
            Row{
                Checkbox(confirmed,{confirmed=it})
                Text("I want to share eligible local history with my other paired devices.",Modifier.padding(top=10.dp))
            }
            Button(enabled=!busy&&confirmed&&passphrase.length>=16,onClick={perform{
                AccountSync.enable(c,passphrase);passphrase="";enabled=true
                AccountSync.sync(c,true);devices=AccountSync.devices(c)
            }}){Text("Enable sync")}
        }else{
            Text("New eligible chats and confirmed memories merge automatically. Existing edits and deletions are not synchronized.")
            Row{
                TextButton(enabled=!busy,onClick={perform{AccountSync.sync(c,true);devices=AccountSync.devices(c)}}){Text("Sync now")}
                TextButton(enabled=!busy,onClick={perform{devices=AccountSync.devices(c)}}){Text("Refresh devices")}
            }
            for(i in 0 until devices.length()){
                val d=devices.getJSONObject(i)
                val id=d.getString("device")
                val label=if(id==AccountSync.device(c))"This device" else "Device "+id.takeLast(8)
                TextButton(enabled=!busy,onClick={perform{
                    snapshot=AccountSync.read(c,id);selected=id;chatIndex=-1
                }}){Text("$label | Revision "+d.getInt("revision"))}
            }
            snapshot?.let{data->
                Text("Shared history",style=MaterialTheme.typography.titleSmall)
                val chats=data.getJSONArray("chats")
                val memories=data.getJSONArray("memories")
                Text("Text chats: "+chats.length()+" | Confirmed memories: "+memories.length())
                for(i in 0 until chats.length()){
                    val chat=chats.getJSONObject(i)
                    TextButton(onClick={chatIndex=if(chatIndex==i)-1 else i}){Text(chat.optString("title","Untitled"))}
                    if(chatIndex==i){
                        val messages=chat.getJSONArray("messages")
                        for(j in 0 until messages.length()){
                            val m=messages.getJSONObject(j)
                            Text(m.getString("role")+": "+m.getString("text"))
                        }
                    }
                }
                var showMemories by remember(selected){mutableStateOf(false)}
                TextButton(onClick={showMemories=!showMemories}){Text(if(showMemories)"Hide memories" else "View memories")}
                if(showMemories)for(i in 0 until memories.length())Text(memories.getJSONObject(i).getString("text"))
                TextButton(enabled=!busy&&selected!=null,onClick={apply=true}){Text("Apply this device's settings")}
            }
            TextButton(enabled=!busy,onClick={AccountSync.disable(c);enabled=false;snapshot=null;devices=JSONArray();selected=null;confirmed=false}){Text("Disable on this device")}
            Text("Disabling stops future uploads; stored encrypted snapshots remain on the server.",style=MaterialTheme.typography.bodySmall)
        }
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if(apply)AlertDialog(onDismissRequest={apply=false},title={Text("Apply shared settings?")},text={Text("Replace local personalization, theme, text size and memory preferences. Chat history will not be overwritten.")},confirmButton={TextButton(onClick={apply=false;selected?.let{id->perform{AccountSync.applySettings(c,id)}}}){Text("Apply")}},dismissButton={TextButton(onClick={apply=false}){Text("Cancel")}})
}
