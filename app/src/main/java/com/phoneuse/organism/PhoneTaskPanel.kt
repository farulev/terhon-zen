package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.phoneuse.app.AppGraph
import com.phoneuse.app.Source
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PhoneTaskPanel(){
    val c=LocalContext.current.applicationContext
    var items by remember{mutableStateOf(emptyList<QueuedPhoneTask>())}
    var enabled by remember{mutableStateOf(true)}
    var expanded by remember{mutableStateOf(false)}
    var server by remember{mutableStateOf("Checking planner")}
    val confirmations by AppGraph.settings.confirmSend.collectAsState(true)
    val scope=rememberCoroutineScope()
    var status by remember{mutableStateOf("")}
    var saved by remember{mutableStateOf<PhoneCheckpoint?>(null)}
    val running by AppGraph.runner.running.collectAsState()
    LaunchedEffect(Unit){
        while(true){
            try {
                val snapshot=withContext(Dispatchers.IO){
                    Triple(PhoneTaskQueue.list(c),PhoneTaskQueue.enabled(c),AndroidCheckpointStore(c).load())
                }
                items=snapshot.first;enabled=snapshot.second;saved=snapshot.third
            } catch(_:Exception){status="Task storage unavailable"}
            delay(1000)
        }
    }
    LaunchedEffect(Unit){
        while(true){
            server=try{
                val h=BotConnection.request(c,"/health")
                if(h.optBoolean("vision"))"Vision online" else if(h.optBoolean("planner"))"Planner online" else "Server connected"
            }catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(_:Exception){if(OfflineModels.ready(c))"Offline model ready" else "Planner unavailable"}
            delay(10000)
        }
    }
    Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(server)
            Text(if(running)"Working" else if(enabled)"Ready" else "Paused")
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            TextButton(onClick={scope.launch{AppGraph.settings.setConfirmSend(!confirmations)}}){
                Text(if(confirmations)"Ask for approval" else "Auto: supported actions")
            }
            TextButton(onClick={expanded=!expanded}){
                Text(if(expanded)"Hide tasks" else if(saved!=null)"Review saved task" else "Tasks ("+items.count{it.state=="queued"}+")")
            }
        }
        MirrorPanel()
        if(expanded){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(if(enabled)"Task processing enabled" else "Task processing paused")
            Switch(checked=enabled,onCheckedChange={v->runCatching{PhoneTaskQueue.enable(c,v);enabled=v}.onFailure{status="Could not save setting"}})
        }
        if(running) TextButton(onClick={PhoneTaskQueue.enable(c,false);enabled=false;AppGraph.runner.stop()}){Text("Pause queue and stop task")}
        saved?.let{cp->
            Text("Saved task: "+cp.goal)
            Text(if(cp.canResume())"Ready to resume from a fresh screen" else "Previous action uncertain - review before continuing")
            Row {
                TextButton(enabled=!running&&cp.canResume(),onClick={AppGraph.runner.send(null,"Resume phone task",Source.APP)}){Text("Resume")}
                TextButton(enabled=!running,onClick={AppGraph.runner.send(null,"Discard phone task",Source.APP)}){Text("Discard checkpoint")}
            }
        }
        for(item in items.takeLast(20)){
            HorizontalDivider()
            Text(BotHandoff.parse(item.goal)?.label() ?: item.goal)
            Text(when(item.state){"review"->"Inactive - not scheduled to run";"running"->"Executing";else->"Queued"})
            if(item.state!="running") TextButton(onClick={runCatching{PhoneTaskQueue.remove(c,item.id)}}){Text("Remove")}
        }
        }
        if(status.isNotBlank())Text(status)
    }
}
