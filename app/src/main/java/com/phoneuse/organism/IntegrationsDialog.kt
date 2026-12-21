package com.phoneuse.organism

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun IntegrationsDialog(onDismiss:()->Unit,onNewChat:()->Unit,onSelect:(String)->Unit){
    AlertDialog(
        onDismissRequest=onDismiss,
        title={Text("Integrations")},
        text={
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){
                for((id,title) in listOf("whatsapp" to "WhatsApp","telegram" to "Telegram","gmail" to "Google Account")){
                    OutlinedButton(onClick={onSelect(id)},modifier=Modifier.fillMaxWidth()){Text(title)}
                }
                HorizontalDivider()
                // alpha113: live view of the Terhon Terrarium, the same feed as terhon.com/terrarium.
                OutlinedButton(onClick={onSelect("terrarium")},modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.fillMaxWidth()){
                        Text("Terrarium")
                        Text("Watch the agents work live",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton={TextButton(onClick=onDismiss){Text("Close")}}
    )
}
