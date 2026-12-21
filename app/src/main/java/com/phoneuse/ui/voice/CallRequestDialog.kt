package com.phoneuse.ui.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ResultReceiver
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

internal fun ordinaryNumber(raw:String):String?{
    val n=raw.trim().replace(Regex("[ ()-]"),"")
    return n.takeIf{Regex("^\\+?[0-9]{7,15}$").matches(it)}
}
@Composable
fun CallRequestDialog(onClose:()->Unit){
    val c=LocalContext.current
    var recipient by remember{mutableStateOf("")}
    var purpose by remember{mutableStateOf("")}
    var error by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var consent by remember{mutableStateOf(false)}
    var textMode by remember{mutableStateOf(android.os.Build.MANUFACTURER.equals("Samsung",true))}
    val alive=remember{java.util.concurrent.atomic.AtomicBoolean(true)}
    DisposableEffect(Unit){onDispose{alive.set(false)}}
    val permissions=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){
        error=if(it[Manifest.permission.RECORD_AUDIO]==false)"Microphone permission is required." else "Tap Call to continue."
    }
    fun launch(n:String,direct:Boolean){
        if(busy||!consent)return
        if(c.getSystemService(AudioManager::class.java).mode!=AudioManager.MODE_NORMAL){error="Another call or audio session is active.";return}
        if(!Settings.canDrawOverlays(c)||(!textMode&&ContextCompat.checkSelfPermission(c,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)){error="Allow microphone and overlay first.";return}
        busy=true
        val acknowledged=java.util.concurrent.atomic.AtomicBoolean(false)
        val handler=Handler(Looper.getMainLooper())
        val receiver=object:ResultReceiver(handler){
            override fun onReceiveResult(code:Int,data:android.os.Bundle?){
                if(!acknowledged.compareAndSet(false,true))return
                if(!alive.get()){c.stopService(Intent(c,CallOverlayService::class.java));return}
                busy=false
                if(code!=1){error="Unable to start Terhon overlay.";return}
                try{
                    c.startActivity(Intent(if(direct)Intent.ACTION_CALL else Intent.ACTION_DIAL,Uri.fromParts("tel",n,null)))
                    onClose()
                }catch(_:Exception){c.stopService(Intent(c,CallOverlayService::class.java));error="Android did not allow the call."}
            }
        }
        try{
            ContextCompat.startForegroundService(c,Intent(c,CallOverlayService::class.java).putExtra("purpose",purpose.trim()).putExtra("textMode",textMode).putExtra("ready",receiver))
            handler.postDelayed({
                if(acknowledged.compareAndSet(false,true)&&alive.get()){
                    busy=false;error="Overlay startup timed out. No call made."
                    c.stopService(Intent(c,CallOverlayService::class.java))
                }
            },6000)
        }catch(_:Exception){busy=false;error="Unable to start call overlay."}
    }
    // Local functions cannot forward-reference one another in Kotlin; dispatch the verified number here.
    fun start(direct:Boolean){
        val n=ordinaryNumber(recipient) ?: return
        if(busy||!consent)return
        if(c.getSystemService(AudioManager::class.java).mode!=AudioManager.MODE_NORMAL){error="Finish the current call or audio session first.";return}
        try{if(c.getSystemService(TelephonyManager::class.java).isEmergencyNumber(n)){error="Use the system Phone app for emergency calls.";return}}
        catch(_:Exception){error="Unable to verify this number. Use the system Phone app.";return}
        if(!Settings.canDrawOverlays(c)){
            try{c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+c.packageName)))}
            catch(_:Exception){error="Allow Terhon to display over other apps in Android settings."}
            return
        }
        val hasMic=ContextCompat.checkSelfPermission(c,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
        val hasCall=ContextCompat.checkSelfPermission(c,Manifest.permission.CALL_PHONE)==PackageManager.PERMISSION_GRANTED
        if((!textMode&&!hasMic)||(direct&&!hasCall)){permissions.launch(if(textMode)arrayOf(Manifest.permission.CALL_PHONE) else if(direct)arrayOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.CALL_PHONE) else arrayOf(Manifest.permission.RECORD_AUDIO));return}
        launch(n,direct)
    }
    AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Make a call")},
        text={Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("Who should I call?")
            OutlinedTextField(value=recipient,onValueChange={if(it.length<=30){recipient=it;error=""}},
                label={Text("Phone number")},placeholder={Text("+ country code")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone),singleLine=true,modifier=Modifier.fillMaxWidth())
            Text("What should I say?")
            OutlinedTextField(value=purpose,onValueChange={if(it.length<=1000)purpose=it},placeholder={Text("Tell them I'll be late.")},minLines=2,maxLines=5,modifier=Modifier.fillMaxWidth())
            TextButton(onClick={com.phoneuse.organism.CapabilityManager.openSettings(c)}){Text("Set up Live Caption")}
            if(android.os.Build.MANUFACTURER.equals("Samsung",true))Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Checkbox(checked=textMode,onCheckedChange={textMode=it});Text("Samsung Text Call experiment")}
            Text(if(textMode)"After answer, manually select Text Call. Requires Samsung support, Accessibility and your configured Gemini key. Captions are sent to Gemini only in this test." else "After answer, turn on speakerphone. Two-way audio is experimental.",style=MaterialTheme.typography.bodySmall)
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Checkbox(checked=consent,onCheckedChange={consent=it});Text("The test participant has agreed to AI processing, including sending their test speech or captions to Gemini.")}
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }},
        confirmButton={Button(enabled=!busy&&consent&&ordinaryNumber(recipient)!=null&&purpose.isNotBlank(),onClick={start(true)}){Text(if(busy)"Opening..." else "Call")}},
        dismissButton={TextButton(enabled=!busy,onClick=onClose){Text("Cancel")}}
    )
}
