package com.phoneuse.organism

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FamilyContactsPanel() {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val colors=pu
    var revision by remember { mutableIntStateOf(0) }
    val keys=remember(revision) { ContactRoles.defaults.map { it.key } + FamilyContacts.customKeys(context) }
    val names=remember(revision) { keys.associateWith { FamilyContacts.label(context,it) } }
    var selecting by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val key=selecting
        selecting=""
        val uri=result.data?.data
        if(result.resultCode==Activity.RESULT_OK && uri!=null && ContactRoles.valid(key)) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO){FamilyContacts.bind(context,key,uri)}
                    revision++
                    custom=""
                    message="Contact linked on this device. Calls will ask for confirmation."
                } catch(e:CancellationException){throw e}
                catch(_:Exception){message="Could not read the selected number. Check Contacts permission."}
            }
        }
    }
    fun choose(key:String) {
        selecting=key
        try{picker.launch(Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE))}
        catch(_:Exception){selecting="";message="Contact picker unavailable."}
    }
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Link family, friends or any nickname. Stored only on this phone.",color=colors.textSub)
        TextButton(onClick={expanded=!expanded}){Text(if(expanded) "Show fewer roles" else "Manage all contacts")}
        for(key in keys.filter { expanded || it in setOf("mom","dad") || names[it]!=null }){
            val name=names[key]
            val label=ContactRoles.defaults.firstOrNull{it.key==key}?.label ?: key.removePrefix("custom:")
            Text("$label: "+(name ?: "Not linked"),color=colors.text)
            Row{
                TextButton(onClick={choose(key)}){Text(if(name==null) "Choose contact" else "Change contact")}
                if(name!=null)TextButton(onClick={
                    FamilyContacts.clear(context,key)
                    revision++
                }){Text("Unlink")}
            }
        }
        if(expanded){
            HorizontalDivider()
            OutlinedTextField(custom,{custom=it},label={Text("Custom role or nickname")},singleLine=true,modifier=Modifier.fillMaxWidth())
            val key=ContactRoles.customKey(custom)
            TextButton(enabled=key!=null,onClick={key?.let{choose(it)}}){Text("Link custom contact")}
        }
        if(message.isNotEmpty())Text(message,color=colors.textSub)
    }
}
