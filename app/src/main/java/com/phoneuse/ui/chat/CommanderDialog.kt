package com.phoneuse.ui.chat

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import java.util.concurrent.TimeUnit

internal object CommanderConnection {
    const val USB="http://127.0.0.1:18469"
    const val REMOTE="https://desktop-5g4e4ps.tail8fc8d1.ts.net"
    data class Config(val endpoint:String,val token:String)
    private val secret=com.phoneuse.security.KeystoreSecretBox("terhon_commander_pairing_v1")
    private fun prefs(c:android.content.Context)=c.getSharedPreferences("terhon_commander",android.content.Context.MODE_PRIVATE)
    @Synchronized private fun importPending(c:android.content.Context):Config? {
        val file=File(c.filesDir,"commander-pairing.pending")
        if(!file.isFile)return null
        return try{
            require(file.length() in 1..512)
            val d=JSONObject(file.readText())
            val cfg=Config(d.getString("endpoint"),d.getString("token"))
            save(c,cfg.endpoint,cfg.token)
            cfg
        }finally{file.delete()}
    }
    suspend fun verifyProvisioned(c:android.content.Context)=withContext(Dispatchers.IO){
        val cfg=try{importPending(c)}catch(e:Exception){android.util.Log.w("TerhonCommander","USB pairing import failed");null} ?: return@withContext
        android.util.Log.i("TerhonCommander","USB pairing imported into Android Keystore")
        for(endpoint in listOf(REMOTE,USB)){
            try{
                val count=request(endpoint,cfg.token,"/tools").getJSONArray("tools").length()
                val check=request(endpoint,cfg.token,"/swarm",JSONObject().put("prompt","List directory D:/FARULEV/Terhon-Commander"))
                require(check.optBoolean("ok")&&check.optString("text").contains("client.mjs"))
                android.util.Log.i("TerhonCommander","PAIR_TEST "+(if(endpoint==REMOTE)"INTERNET" else "USB")+" PASS tools="+count)
            }catch(e:Exception){android.util.Log.w("TerhonCommander","PAIR_TEST "+(if(endpoint==REMOTE)"INTERNET" else "USB")+" FAILED "+e.javaClass.simpleName)}
        }
    }
    fun reachableEndpoint(cfg:Config):String {
        for(ep in listOf(cfg.endpoint,if(cfg.endpoint==REMOTE)USB else REMOTE).distinct()){
            try{if(request(ep,cfg.token,"/tools").getJSONArray("tools").length()>0)return ep}catch(_:Exception){}
        }
        error("Commander unavailable on Internet and USB")
    }
    fun config(c:android.content.Context):Config?=runCatching{
        importPending(c)?.let{return it}
        val value=prefs(c).getString("connection",null)?:return null
        val d=JSONObject(checkNotNull(secret.open(value)))
        Config(d.getString("endpoint"),d.getString("token"))
    }.getOrNull()
    fun save(c:android.content.Context,endpoint:String,token:String){
        require(endpoint==USB||endpoint==REMOTE)
        require(token.matches(Regex("[a-f0-9]{64}")))
        check(prefs(c).edit().putString("connection",secret.seal(JSONObject().put("endpoint",endpoint).put("token",token).toString())).commit())
    }
    fun clear(c:android.content.Context){prefs(c).edit().remove("connection").apply()}
    fun matches(prompt:String):Boolean{
        val q=prompt.removePrefix("SWARM: ").trim()
        if(q.startsWith("@commander ",true)||Regex("""^(run (the )?command|execute (the )?command|выполни команду|запусти команду)\s*:""",RegexOption.IGNORE_CASE).containsMatchIn(q))return true
        if(Regex("""\b(delete|remove|rename|move|write|edit|create|replace|install|run|execute|fix|modify)\b|удал|переимен|перемест|запиш|записать|редакт|созда|замени|установ|запуст|выполн|исправ|измени""",RegexOption.IGNORE_CASE).containsMatchIn(q))return false
        return Regex("""[A-Za-z]:[\\/]""").containsMatchIn(q)&&Regex("""list|directory|folder|files|contents|read|show|open|inspect|analy[sz]e|check|stat|metadata|каталог|папк|список файлов|содержимое|прочит|покаж|открой|проверь|проанализ|изучи|информаци|размер""",RegexOption.IGNORE_CASE).containsMatchIn(q)
    }
    fun request(endpoint:String,token:String,path:String,data:JSONObject?=null):JSONObject {
        require(endpoint==USB||endpoint==REMOTE){"Use USB or the private Tailscale endpoint"}
        require(token.matches(Regex("[a-f0-9]{64}"))){"Enter pairing token from Terhon Desktop"}
        val conn=URL(endpoint+path).openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection
        try {
            conn.instanceFollowRedirects=false
            conn.connectTimeout=6000
            conn.readTimeout=65000
            conn.setRequestProperty("Authorization","Bearer "+token)
            if(data!=null){
                conn.requestMethod="POST"
                conn.doOutput=true
                conn.setRequestProperty("Content-Type","application/json")
                conn.outputStream.use{it.write(data.toString().toByteArray(Charsets.UTF_8))}
            }
            val code=conn.responseCode
            val stream=if(code in 200..299)conn.inputStream else conn.errorStream
            val content=stream?.bufferedReader()?.use{it.readText()} ?: ""
            if(code !in 200..299)error("PC connection: HTTP "+code+" "+content.take(400))
            return JSONObject(content)
        }finally{conn.disconnect()}
    }
}

private fun phoneCall(root:File, name:String, args:JSONObject):String {
    fun file():File {
        val f=File(root,args.optString("path",".")).canonicalFile
        require(f==root.canonicalFile||f.path.startsWith(root.canonicalPath+File.separator)){"Path outside Commander workspace"}
        return f
    }
    return when(name){
        "list_directory"->file().listFiles()?.sortedBy{it.name}?.joinToString("\n"){(if(it.isDirectory)"[DIR] " else "[FILE] ")+it.name} ?: error("Directory unavailable")
        "read_file"->file().let{require(it.isFile&&it.length()<=1048576){"Not a file or larger than 1 MB"};it.readText()}
        "write_file"->file().let{require(it!=root);val text=args.getString("content");require(text.length<=1048576);it.parentFile?.mkdirs();it.writeText(text); "Saved "+it.name}
        "create_directory"->file().let{if(!it.isDirectory&&!it.mkdirs())error("Cannot create directory");"Ready "+it.name}
        "start_process"->{
            val log=File.createTempFile("cmd-", ".log",root)
            try{
                val p=ProcessBuilder("/system/bin/sh","-c",args.getString("command")).directory(root).redirectErrorStream(true).redirectOutput(log).start()
                if(!p.waitFor(15,TimeUnit.SECONDS)){p.destroyForcibly();error("Process timed out (15 seconds)")}
                "Exit "+p.exitValue()+"\n"+log.inputStream().use{it.readNBytes(65536).toString(Charsets.UTF_8)}
            }finally{log.delete()}
        }
        else->error("Unsupported phone tool")
    }
}

@Composable
fun CommanderDialog(onClose:()->Unit){
    val context=LocalContext.current
    val root=remember{File(context.filesDir,"commander").apply{mkdirs()}}
    val scope=rememberCoroutineScope()
    var pc by remember{mutableStateOf(false)}
    val existing=remember{CommanderConnection.config(context)}
    var token by remember{mutableStateOf(existing?.token.orEmpty())}
    var endpoint by remember{mutableStateOf(existing?.endpoint?:CommanderConnection.REMOTE)}
    var tools by remember{mutableStateOf(listOf("list_directory","read_file","write_file","create_directory","start_process"))}
    var selected by remember{mutableStateOf("list_directory")}
    var args by remember{mutableStateOf("""{"path":"."}""")}
    var result by remember{mutableStateOf("Ready. Phone workspace is private to Terhon.")}
    var busy by remember{mutableStateOf(false)}
    var choose by remember{mutableStateOf(false)}
    fun example(n:String):String=when(n){
        "list_directory"->if(pc)"""{"path":"D:/FARULEV","depth":1}""" else """{"path":"."}"""
        "read_file"->if(pc)"""{"path":"D:/FARULEV/AGENTS.md"}""" else """{"path":"note.txt"}"""
        "write_file"->if(pc)"""{"path":"D:/FARULEV/commander-note.txt","content":"Hello","mode":"rewrite"}""" else """{"path":"note.txt","content":"Hello"}"""
        "start_process"->if(pc)"""{"command":"Get-Date","timeout_ms":5000}""" else """{"command":"pwd; id"}"""
        "create_directory"->if(pc)"""{"path":"D:/FARULEV/commander-workspace"}""" else """{"path":"workspace"}"""
        else->"{}"
    }
    fun run(block:suspend ()->String){busy=true;scope.launch{
        try{result=withContext(Dispatchers.IO){block()}.take(65536)}
        catch(e:Exception){result=e.message?:"Operation failed"}
        finally{busy=false}
    }}
    Dialog(onDismissRequest={if(!busy)onClose()}){
        Surface(shape=MaterialTheme.shapes.large){
            Column(Modifier.fillMaxWidth().padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Terhon Commander",style=MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Button(enabled=!busy,onClick={pc=false;tools=listOf("list_directory","read_file","write_file","create_directory","start_process");selected="list_directory";args=example(selected);result="Phone workspace ready"}){Text("Phone")}
                    Button(enabled=!busy,onClick={pc=true;tools=emptyList();selected="list_directory";args=example(selected);result="Pair from Terhon Desktop"}){Text("PC")}
                }
                if(pc){
                    Text("Use private Tailscale internet or USB. Enter the pairing token from Desktop Commander.")
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(enabled=!busy,onClick={endpoint=CommanderConnection.REMOTE;tools=emptyList()}){Text("Internet")}
                        OutlinedButton(enabled=!busy,onClick={endpoint=CommanderConnection.USB;tools=emptyList()}){Text("USB")}
                    }
                    Text(endpoint)
                    TextButton(enabled=!busy,onClick={CommanderConnection.clear(context);token="";tools=emptyList();result="Pairing cleared"}){Text("Forget pairing")}

                    OutlinedTextField(token,{token=it.trim()},label={Text("Pairing token")},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth())
                    Button(enabled=!busy,onClick={run{
                        val a=CommanderConnection.request(endpoint,token,"/tools").getJSONArray("tools")
                        CommanderConnection.save(context,endpoint,token)
                        val names=(0 until a.length()).map{a.getJSONObject(it).getString("name")}
                        withContext(Dispatchers.Main){tools=names;selected=names.firstOrNull{it=="list_directory"}?:names.firstOrNull().orEmpty();args=example(selected)}
                        "Connected: "+names.size+" PC tools"
                    }}){Text("Connect")}
                }
                Box{
                    OutlinedButton(enabled=!busy&&tools.isNotEmpty(),onClick={choose=true}){Text(selected)}
                    DropdownMenu(expanded=choose,onDismissRequest={choose=false}){
                        tools.forEach{n->DropdownMenuItem(text={Text(n)},onClick={selected=n;args=example(n);choose=false})}
                    }
                }
                OutlinedTextField(args,{args=it},label={Text("JSON arguments")},modifier=Modifier.fillMaxWidth(),minLines=3,maxLines=5)
                Button(enabled=!busy&&selected in tools,onClick={val name=selected;val raw=args;val target=pc;val key=token;val address=endpoint;run{
                    if(target) {
                        val response=CommanderConnection.request(address,key,"/call",JSONObject().put("name",name).put("args",JSONObject(raw)))
                        val entries=response.optJSONArray("content")
                        if(entries==null)response.toString(2) else (0 until entries.length()).joinToString("\n"){entries.getJSONObject(it).optString("text",entries.getJSONObject(it).toString())}
                    } else phoneCall(root,name,JSONObject(raw))
                }}){Text(if(busy)"Running..." else "Run")}
                Text(result,modifier=Modifier.heightIn(max=240.dp).verticalScroll(rememberScrollState()))
                TextButton(enabled=!busy,onClick=onClose){Text("Close")}
            }
        }
    }
}
