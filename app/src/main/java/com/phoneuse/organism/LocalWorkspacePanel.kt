package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LocalWorkspacePanel() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val colors = pu
    var goal by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var items by remember { mutableStateOf(emptyList<WorkspaceItem>()) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var modelReady by remember { mutableStateOf(false) }
    suspend fun refresh() {
        val state = withContext(Dispatchers.IO) { LocalWorkspace.list(context) to OfflineModels.ready(context) }
        items=state.first
        modelReady=state.second
    }
    fun action(block: () -> Unit) {
        if(busy) return
        scope.launch {
            busy=true
            error=""
            try {
                withContext(Dispatchers.IO){block()}
                refresh()
            } catch(e:CancellationException){throw e}
            catch(_:Exception){error="Workspace storage or scheduling unavailable."}
            finally{busy=false}
        }
    }
    LaunchedEffect(Unit) {
        while(true){
            try { refresh() }
            catch(e:CancellationException){throw e}
            catch(_:Exception){error="Workspace storage could not be read."}
            delay(1500)
        }
    }
    Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Local work queue",color=colors.text)
        Text("Plan and prepare text using supplied material. Saved locally across app restarts. No browser, contact imports or message sending in this workspace.",color=colors.textSub)
        Text(if(modelReady) "Offline model ready" else "Offline AI model needed (Settings > Offline AI). Tasks can be saved before download.",color=colors.textSub)
        OutlinedTextField(goal,{goal=it.take(400)},label={Text("Task / goal")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(source,{source=it.take(550)},label={Text("Known facts / source text (optional)")},modifier=Modifier.fillMaxWidth())
        Button(enabled=!busy&&goal.isNotBlank(),onClick={
            val g=goal; val s=source
            action {
                val item=LocalWorkspace.create(context,g,s)
                LocalWorkspace.enqueue(context,item.id)
            }
            goal="";source=""
        }) {Text("Save and queue")}
        if(error.isNotBlank()) Text(error,color=colors.textSub)
        for(item in items) {
            HorizontalDivider()
            Text(item.goal,color=colors.text)
            Text(when {
                item.complete -> "Draft ready - verify before use"
                item.paused -> "Paused"
                item.error.isNotBlank() -> item.error
                item.plan.isNotBlank() -> "Plan saved - draft pending"
                else -> "Queued - waiting for local execution"
            },color=colors.textSub)
            Row {
                TextButton(onClick={expanded=if(expanded==item.id)null else item.id}) {
                    Text(if(expanded==item.id)"Hide" else "Details")
                }
                if(!item.complete) {
                    TextButton(enabled=!busy,onClick={action{LocalWorkspace.enqueue(context,item.id)}}){Text("Resume")}
                    if(!item.paused)TextButton(enabled=!busy,onClick={action{LocalWorkspace.pause(context,item.id)}}){Text("Pause")}
                }
                TextButton(enabled=!busy,onClick={action{LocalWorkspace.remove(context,item.id)}}){Text("Delete")}
            }
            if(expanded==item.id) SelectionContainer {
                Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    if(item.plan.isNotBlank()) Text("Plan: "+item.plan,color=colors.textSub)
                    if(item.answer.isNotBlank()) Text(item.answer,color=colors.text)
                }
            }
        }
    }
}
