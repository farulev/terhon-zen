package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OfflineModelPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = pu
    var status by remember { mutableStateOf(OfflineModels.Status()) }
    var offline by remember { mutableStateOf(OfflineModels.preferOffline(context)) }
    var busy by remember { mutableStateOf(false) }
    var mobile by remember { mutableStateOf(false) }
    var serverPhone by remember { mutableStateOf(TerhonAgentPlanner.enabled(context)) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            try { status = OfflineModels.status(context) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = OfflineModels.Status(message = "Storage or download unavailable") }
            delay(if (status.active) 1000 else 3000)
        }
    }
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Qwen2.5 0.5B • 547 MB", color = c.text)
        Text(status.message, color = c.textSub)
        if (!status.ready) {
            if (!status.active) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Allow mobile data (547 MB)", Modifier.weight(1f), color = c.text)
                    Switch(checked = mobile, onCheckedChange = { mobile = it })
                }
            }
            Button(enabled = !busy && !status.active, onClick = {
                scope.launch {
                    busy = true
                    error = ""
                    try { OfflineModels.download(context, mobile); status = OfflineModels.status(context) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = "Cannot start download. Check storage and connection." }
                    finally { busy = false }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Download offline model") }
            if (status.active) TextButton(onClick = {
                scope.launch { OfflineModels.cancel(context); status = OfflineModels.status(context) }
            }) { Text("Cancel download") }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Use offline model", Modifier.weight(1f), color = c.text)
                Switch(checked = offline, onCheckedChange = { offline = it; OfflineModels.setOffline(context, it) })
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Server phone planning (pilot)", Modifier.weight(1f), color = c.text)
            Switch(checked = serverPhone, onCheckedChange = {
                serverPhone = it
                TerhonAgentPlanner.setEnabled(context,it)
            })
        }
        Text("Optional: general phone tasks use your Terhon server when enabled, unless offline mode is selected. Sends limited screen text and your task, no screenshots. Native contact lookup and call confirmation remain local. Requires an authorized account and deployed API.", color = c.textSub)
        LaptopPlannerPanel()
        if (error.isNotEmpty()) Text(error, color = c.danger)
        Text("Experimental: start a free-form phone task with Phone: followed by your request. Local taps and text entries require review. The small model may fail to plan complex tasks.", color = c.textSub)
    }
}
