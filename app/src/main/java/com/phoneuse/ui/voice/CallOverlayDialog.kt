package com.phoneuse.ui.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

@Composable
fun CallOverlayDialog(onClose:()->Unit){
    val c=LocalContext.current
    var error by remember{mutableStateOf("")}
    val mic=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        error=if(granted)"Microphone enabled. Tap Open overlay." else "Microphone permission denied."
    }
    fun open(){
        if(!Settings.canDrawOverlays(c)){
            try{c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+c.packageName)))}
            catch(_:Exception){error="Open Android Settings and allow Terhon to display over other apps."}
            return
        }
        if(ContextCompat.checkSelfPermission(c,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            mic.launch(Manifest.permission.RECORD_AUDIO);return
        }
        try{
            ContextCompat.startForegroundService(c,Intent(c,CallOverlayService::class.java))
            onClose()
            // Open the dialer only. Never dial an arbitrary number during this prototype.
            c.startActivity(Intent(Intent.ACTION_DIAL))
        }catch(_:Exception){error="Unable to open overlay or dialer."}
    }
    AlertDialog(onDismissRequest=onClose,title={Text("Make a call")},
        text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Experimental voice overlay")
            Text("Terhon stays above the Phone app. Use a test call with a consenting participant, turn on speakerphone and then tap Start voice test. Android may block the microphone or prevent the AI voice from reaching the other person.")
            Text("No automatic dialing or direct telephone audio access yet. Audio is sent to the configured Gemini voice service only when you start the test.")
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }},
        confirmButton={TextButton(onClick={open()}){Text(if(Settings.canDrawOverlays(c))"Open overlay" else "Allow overlay")}},
        dismissButton={TextButton(onClick=onClose){Text("Cancel")}}
    )
}
