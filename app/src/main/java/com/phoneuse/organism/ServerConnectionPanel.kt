package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The same authenticated connection used by the Bot and the visual planner. */
@Composable
fun ServerConnectionPanel(){
    val c=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var endpoint by remember{mutableStateOf("http://127.0.0.1:18341")}
    var token by remember{mutableStateOf("")}
    var detail by remember{mutableStateOf("Checking connection")}
    var expanded by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    suspend fun refresh(){
        val cfg=withContext(Dispatchers.IO){BotConnection.config(c)}
        if(cfg==null){detail="Not paired";return}
        endpoint=cfg.endpoint
        detail=try{
            val h=BotConnection.request(c,"/health")
            "Connected | Bot: ready | Vision: "+(if(h.optBoolean("vision"))"ready" else "unverified")+
                " | Text planner: "+(if(h.optBoolean("planner"))"ready" else "unverified")
        }catch(e:CancellationException){throw e}
        catch(_:Exception){"Paired, server unreachable"}
    }
    LaunchedEffect(Unit){refresh()}
    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(detail)
        TextButton(onClick={scope.launch{refresh()}}){Text("Check connection")}
        TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Hide connection details" else "Edit connection")}
        if(expanded){
            OutlinedTextField(endpoint,{endpoint=it},label={Text("Private server endpoint")},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(token,{token=it},label={Text("Pairing token")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
            Button(enabled=!busy&&token.isNotBlank(),onClick={
                scope.launch{
                    busy=true
                    try{withContext(Dispatchers.IO){BotConnection.save(c,endpoint,token)};token="";refresh();expanded=false}
                    catch(e:CancellationException){throw e}
                    catch(_:Exception){detail="Connection settings invalid"}
                    finally{busy=false}
                }
            }){Text("Save connection")}
        }
        PhoneGatewayPanel()
        MirrorPanel()
        Text("USB or private Tailscale HTTPS. This connects Bot and Agent; plugins retain their own authorization.",style=MaterialTheme.typography.bodySmall)
    }
}
