package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LaptopPlannerPanel() {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val colors=pu
    var enabled by remember { mutableStateOf(LaptopPlanner.configured(context)) }
    var expanded by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    HorizontalDivider()
    Text("Independent laptop peer",color=colors.text)
    Text(if(enabled) "Configured as a backup planner" else "Not configured",color=colors.textSub)
    Text("Connect directly to your private Tailscale HTTPS model endpoint. When enabled, planning may send the task and limited screen text to the laptop if the server is unreachable. The laptop does not need a Terhon server login.",color=colors.textSub)
    TextButton(onClick={expanded=!expanded}) { Text(if(expanded) "Hide configuration" else "Configure laptop") }
    if(expanded) {
        OutlinedTextField(url,{url=it},label={Text("Private HTTPS address (.ts.net)")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(model,{model=it},label={Text("Model ID")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(token,{token=it},label={Text("Laptop API token")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
        Button(enabled=!busy&&url.isNotBlank()&&model.isNotBlank()&&token.isNotBlank(),onClick={
            scope.launch {
                busy=true
                try {
                    withContext(Dispatchers.IO){LaptopPlanner.save(context,url,model,token)}
                    enabled=true; token=""; message="Configuration saved. Connectivity is not yet verified."; expanded=false
                } catch(e:CancellationException){throw e}
                catch(_:Exception){message="Invalid configuration. Use your private HTTPS endpoint, model ID and API token."}
                finally{busy=false}
            }
        }) { Text("Save and enable backup") }
    }
    if(enabled) TextButton(onClick={LaptopPlanner.disable(context);enabled=false;message="Laptop backup disabled."}){Text("Disable laptop backup")}
    if(message.isNotEmpty()) Text(message,color=colors.textSub)
}
