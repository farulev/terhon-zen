package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.phoneuse.service.PhoneUseAccessibilityService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** User-visible, cancellable internet diagnostics. No screen data or input commands. */
@Composable
fun PhoneGatewayPanel() {
    val c = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val account by TerhonAccount.status.collectAsState()
    val id = account.accountId.takeIf { account.signedIn }
    var running by remember(id) { mutableStateOf(false) }
    var busy by remember(id) { mutableStateOf(false) }
    var status by remember(id) { mutableStateOf("Disconnected") }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(id, running) {
        if (id == null || !running) return@LaunchedEffect
        try {
            PhoneGatewayClient.liveSession(c, {
                JSONObject().put("accessibility", PhoneUseAccessibilityService.connected.value)
                    .put("screenCapture", false).put("executor", false).put("remoteEnabled", false)
            }, { message -> scope.launch { status = message } })
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { status = "Connection unavailable" }
        finally { running = false }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Internet device connection", style = MaterialTheme.typography.titleSmall)
        Text(if (id == null) "Sign in to Terhon first" else status)
        Text("Diagnostics only. Screen control is not available in this version.", style = MaterialTheme.typography.bodySmall)
        Row {
            TextButton(enabled = id != null && !busy, onClick = {
                if (running) { running = false; status = "Disconnected" }
                else confirm = true
            }) { Text(if (running) "Disconnect" else "Connect via Internet") }
            TextButton(enabled = id != null && !busy && !running, onClick = {
                scope.launch {
                    busy = true
                    try { status = if (PhoneGatewayClient.revoke(c)) "Device unlinked" else "Unlink failed" }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { status = "Unlink failed" }
                    finally { busy = false }
                }
            }) { Text("Unlink") }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Connect this device?") },
        text = { Text("Register this phone to your Terhon account and send connection and permission status over encrypted Internet. No screenshots or remote control. Disconnect at any time.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                val owner = id ?: return@TextButton
                scope.launch {
                    busy = true
                    try {
                        val linked = withContext(Dispatchers.IO) { PhoneGatewayClient.linked(c, owner) }
                        val ok = linked || PhoneGatewayClient.register(c, android.os.Build.MODEL.take(100), true)
                        if (ok && TerhonAccount.status.value.accountId == owner) {
                            status = "Connecting"; running = true
                        } else status = "Registration failed or account changed"
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { status = "Connection unavailable" }
                    finally { busy = false }
                }
            }) { Text("Connect") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}
