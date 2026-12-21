package com.phoneuse.organism

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Conversational onboarding. No credentials enter an LLM prompt or chat history. */
@Composable
fun IntegrationSetupCard(provider:String,onClose:()->Unit,modifier:Modifier=Modifier){
    val account by TerhonAccount.status.collectAsState()
    val title=when(provider){"whatsapp"->"WhatsApp";"telegram"->"Telegram";else->"Google Account"}
    var details by remember(provider,account.accountId){mutableStateOf("")}
    var reviewed by remember(provider,account.accountId){mutableStateOf(false)}
    val email=account.email?.takeIf{account.signedIn&&it.isNotBlank()}
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Text("Connect $title",style=MaterialTheme.typography.headlineSmall)
        Text("Swarm",style=MaterialTheme.typography.labelLarge)
        Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceVariant){
            Text(when(provider){
                "whatsapp"->"Which phone number is linked to your WhatsApp account?"
                "telegram"->"Which phone number is linked to your Telegram account?"
                else->if(email!=null)"Would you like to connect Gmail for $email?" else "Which Google account would you like to connect?"
            },modifier=Modifier.padding(16.dp))
        }
        Text("Account linking is not yet available. You can review the setup here; no account information is sent to a server.",style=MaterialTheme.typography.bodySmall)
        if(provider!="gmail"||email==null){
            OutlinedTextField(value=details,onValueChange={if(it.length<=120){details=it;reviewed=false}},
                label={Text(if(provider=="gmail")"Email address" else "Phone number")},
                placeholder={Text(if(provider=="gmail")"name@example.com" else "+ country code")},
                singleLine=true,modifier=Modifier.fillMaxWidth())
        }
        Button(enabled=if(provider=="gmail")email!=null||details.trim().contains("@") else Regex("^\\+[0-9][0-9 ()-]{6,23}$").matches(details.trim()),
            onClick={reviewed=true},modifier=Modifier.fillMaxWidth()){Text("Continue")}
        if(reviewed)Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceVariant){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(when(provider){
                    "whatsapp"->"Next: authorize a new linked device using a QR code or pairing code."
                    "telegram"->"Next: authorize an isolated Telegram client session."
                    else->"Next: grant Gmail permissions through Google OAuth."
                })
                Text("The authorization worker is not deployed. Nothing has been connected or sent.")
            }
        }
        Text("Never send your password or login code in chat. Authorization will use a dedicated secure provider flow.",style=MaterialTheme.typography.bodySmall)
        TextButton(onClick=onClose){Text("Back to Swarm")}
    }
}
