package com.phoneuse.ui.chat

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
fun CommanderSessionDialog(initial:String,onClose:()->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var input by remember{mutableStateOf(initial.replace(Regex("""^@terhoncommander(?:\s+|$)""",RegexOption.IGNORE_CASE),"").trim())}
    var state by remember{mutableStateOf(JSONObject())}
    var error by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var endpoint by remember{mutableStateOf<String?>(null)}
    suspend fun request(action:String,extra:JSONObject=JSONObject()):JSONObject=withContext(Dispatchers.IO){
        val cfg=CommanderConnection.config(c)?:error("Pair Commander from the side menu first.")
        val ep=endpoint?:CommanderConnection.reachableEndpoint(cfg)
        try{
            val r=CommanderConnection.request(ep,cfg.token,"/session",extra.put("action",action))
            withContext(Dispatchers.Main){endpoint=ep}
            r
        }catch(e:Exception){withContext(Dispatchers.Main){endpoint=null};throw e}
    }
    fun perform(action:String,extra:JSONObject=JSONObject()){
        if(busy)return
        busy=true
        scope.launch{
            try{state=request(action,extra);error=""}
            catch(e:CancellationException){throw e}
            catch(e:Exception){error=e.message?:"Commander unavailable"}
            finally{busy=false}
        }
    }
    LaunchedEffect(Unit){
        try{
            state=request("status")
            if(input.isNotBlank()&&state.optString("status") in setOf("idle","stopped","completed")){
                state=request("start",JSONObject().put("goal",input).put("auto",true));input=""
            }
        }catch(e:CancellationException){throw e}catch(e:Exception){error=e.message?:"Commander unavailable"}
        while(true){
            delay(1800)
            if(!busy)try{state=request("status");error=""}catch(e:CancellationException){throw e}catch(e:Exception){error=e.message?:"Disconnected"}
        }
    }
    Dialog(onDismissRequest=onClose){
        Surface(shape=MaterialTheme.shapes.large){
            Column(Modifier.fillMaxWidth().padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Terhon Commander",style=MaterialTheme.typography.titleLarge)
                Text(state.optString("status","Connecting")+" | step "+state.optInt("step"))
                Text(state.optString("message"))
                if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
                Text(state.optString("goal"))
                OutlinedTextField(input,{input=it},label={Text("Task or next instruction")},modifier=Modifier.fillMaxWidth(),minLines=2,maxLines=4)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Checkbox(checked=state.optBoolean("auto",true),enabled=!busy,onCheckedChange={perform("auto",JSONObject().put("enabled",it))})
                    Text("Auto Continue",modifier=Modifier.padding(top=12.dp))
                }
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Button(enabled=!busy&&!state.optBoolean("busy")&&input.isNotBlank()&&state.optString("status")!="running",onClick={val g=input;input="";perform("start",JSONObject().put("goal",g).put("auto",state.optBoolean("auto",true)))}){Text("Start")}
                    Button(enabled=!busy&&!state.optBoolean("busy"),onClick={val g=input;input="";perform("continue",JSONObject().put("instruction",g))}){Text("Continue")}
                }
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    OutlinedButton(enabled=!busy,onClick={perform("pause")}){Text("Pause")}
                    OutlinedButton(enabled=!busy,onClick={perform("stop")}){Text("Stop")}
                    TextButton(onClick=onClose){Text("Close")}
                }
                Text("Closing this screen does not stop the PC session.")
                val a=state.optJSONArray("history")
                val text=if(a==null)"" else (0 until a.length()).joinToString("\n\n"){val e=a.getJSONObject(it);e.optString("tool")+" | "+(if(e.optBoolean("ok"))"OK" else "ERROR")+"\n"+e.optString("result")}
                Text(text,modifier=Modifier.heightIn(max=260.dp).verticalScroll(rememberScrollState()))
            }
        }
    }
}
