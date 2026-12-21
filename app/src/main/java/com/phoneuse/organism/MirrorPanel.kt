package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MirrorPanel(){
    val c=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var enabled by remember{mutableStateOf(false)}
    var running by remember{mutableStateOf(false)}
    var reachable by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var state by remember{mutableStateOf("Checking USB")}
    var confirm by remember{mutableStateOf(false)}
    val account by TerhonAccount.status.collectAsState()
    var autoConnect by remember{mutableStateOf(false)}
    suspend fun refresh(action:String="status"){
        try{
            val r=MirrorConnection.request(c,action)
            reachable=true;enabled=r.getBoolean("enabled");running=r.getBoolean("running")
            state=if(running)"Laptop screen connected" else if(enabled)"Reconnecting over USB" else "Disconnected"
        }catch(e:CancellationException){throw e}
        catch(_:Exception){reachable=false;state="Host unavailable"}
    }
    fun perform(action:String){
        if(busy)return
        scope.launch{busy=true;try{refresh(action)}finally{busy=false}}
    }
    LaunchedEffect(Unit){
        while(true){if(!busy)refresh();delay(3000)}
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(state,modifier=Modifier.weight(1f).padding(top=10.dp))
            TextButton(enabled=reachable&&!busy,onClick={
                if(enabled||running){MirrorConsent.clear(c);perform("stop")} else {autoConnect=false;confirm=true}
            }){Text(if(enabled||running)"Stop mirror" else "Connect device")}
        }
        if(running)Text("Use one controller at a time.",style=MaterialTheme.typography.bodySmall)
    }
    if(confirm)AlertDialog(
        onDismissRequest={confirm=false},
        title={Text("Connect screen to laptop?")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("The paired laptop will display and control this phone. Stop mirror or unplug USB to disconnect.")
            if(account.signedIn&&account.accountId!=null)Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                Checkbox(checked=autoConnect,onCheckedChange={autoConnect=it})
                Text("Automatically reconnect after signing in to this Terhon account")
            }
        }},
        confirmButton={TextButton(onClick={
            confirm=false
            if(autoConnect&&account.signedIn)account.accountId?.let{MirrorConsent.allow(c,it)}
            else MirrorConsent.clear(c)
            perform("start")
        }){Text("Start")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}}
    )
}
