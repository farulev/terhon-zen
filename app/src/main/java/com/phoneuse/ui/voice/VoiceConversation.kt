package com.phoneuse.ui.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.phoneuse.R
import com.phoneuse.app.AppGraph
import com.phoneuse.app.VoiceLanguage
import com.phoneuse.app.voiceLanguageNow
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Explicit foreground audio-to-audio call; the model hears and speaks on the private computer/server. */
@Composable
fun VoiceConversation(mode:String="chat",onTask:((String)->Boolean)?=null,startCamera:Boolean=false,onClose:()->Unit){
    val context=LocalContext.current
    val app=context.applicationContext
    val colors=pu
    val scope=rememberCoroutineScope()
    var session by remember{mutableStateOf<NativeVoiceSession?>(null)}
    var message by remember{mutableStateOf("Connecting")}
    var permissionPending by remember{mutableStateOf(false)}
    var cameraRequested by remember{mutableStateOf(startCamera)}
    var cameraEnabled by remember{mutableStateOf(false)}
    var frontCamera by remember{mutableStateOf(false)}
    var cameraMessage by remember{mutableStateOf("")}
    var shouldConnect by remember{mutableStateOf(false)}
    val close by rememberUpdatedState(onClose)
    val activity=LocalActivity.current
    val lifecycle=(activity as? LifecycleOwner)?.lifecycle
    var foreground by remember{mutableStateOf(lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED)==true)}
    DisposableEffect(activity){
        val previous=activity?.volumeControlStream
        activity?.volumeControlStream=android.media.AudioManager.STREAM_VOICE_CALL
        onDispose{if(previous!=null)activity?.volumeControlStream=previous}
    }
    fun begin(){
        session?.stop()
        val call=NativeVoiceSession(app,mode)
        session=call
        scope.launch{
            val language=AppGraph.voiceLanguageNow()
            val code=when(language){
                VoiceLanguage.AUTO->"auto"
                VoiceLanguage.SYSTEM->Locale.getDefault().language
                else->language.tag?.substringBefore('-') ?: "auto"
            }
            withContext(Dispatchers.IO){call.connect(code)}
        }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){
        permissionPending=false
        val microphone=ContextCompat.checkSelfPermission(app,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
        cameraEnabled=cameraRequested&&ContextCompat.checkSelfPermission(app,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED
        if(cameraRequested&&!cameraEnabled)cameraMessage="Camera permission required. Voice can continue."
        if(microphone)shouldConnect=true else{shouldConnect=false;message="Microphone permission required"}
    }
    fun request(){
        if(com.phoneuse.organism.OfflineModels.preferOffline(app)){
            session?.stop();session=null;shouldConnect=false;cameraEnabled=false;message="Offline: continue in text chat";return
        }
        val required=mutableListOf(Manifest.permission.RECORD_AUDIO)
        if(cameraRequested)required.add(Manifest.permission.CAMERA)
        val missing=required.filter{ContextCompat.checkSelfPermission(app,it)!=PackageManager.PERMISSION_GRANTED}
        if(missing.isEmpty()){
            cameraEnabled=cameraRequested
            shouldConnect=true
        }else if(!permissionPending){
            permissionPending=true
            session?.stop();session=null;cameraEnabled=false
            permission.launch(missing.toTypedArray())
        }
    }
    LaunchedEffect(Unit){request()}
    LaunchedEffect(shouldConnect,foreground,permissionPending,session){
        if(shouldConnect&&foreground&&!permissionPending&&session==null)begin()
    }
    val call=session
    val state=if(call!=null)call.state.collectAsState().value else NativeVoiceSession.State(message)
    val proposal=if(call!=null)call.pendingTask.collectAsState().value else null
    var taskError by remember{mutableStateOf("")}
    DisposableEffect(lifecycle){
        val obs=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_RESUME)foreground=true
            if(event==Lifecycle.Event.ON_PAUSE){
                foreground=false
                session?.stop()
                session=null
                if(!permissionPending){cameraEnabled=false;shouldConnect=false;close()}
            }
        }
        lifecycle?.addObserver(obs)
        onDispose{lifecycle?.removeObserver(obs);session?.stop()}
    }
    val active=state.phase in setOf("Listening","Processing speech","Speaking","Connecting","Reconnecting")
    Dialog(onDismissRequest={session?.stop();close()}){
        Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(28.dp),color=colors.surface){
            Column(Modifier.fillMaxWidth().heightIn(max=720.dp).verticalScroll(rememberScrollState()).padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)){
                HeartbeatLogo(state.phase,state.level,modifier=Modifier.size(if(cameraEnabled)48.dp else 96.dp))
                Text(if(cameraEnabled)"Camera + Voice" else "Voice",style=MaterialTheme.typography.titleLarge)
                Text(state.phase,textAlign=TextAlign.Center)
                if(cameraEnabled&&foreground&&active){
                    LiveCameraPreview(frontCamera,Modifier.fillMaxWidth().height(220.dp),
                        onFrame={call?.sendImage(it)},onStatus={cameraMessage=it})
                    Text("Camera is shared while this call is open.",style=MaterialTheme.typography.bodySmall,textAlign=TextAlign.Center)
                    Text(if(state.cameraFrames>0)"Frames received: ${state.cameraFrames}" else "Waiting for camera connection",style=MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        TextButton(onClick={frontCamera=!frontCamera;cameraMessage="Switching camera"}){Text("Flip camera")}
                        Button(enabled=state.cameraFrames>0,onClick={
                            cameraMessage=if(call?.sendCameraQuestion()==true)"Describing view…" else "Waiting for camera connection"
                        }){Text("Describe view")}
                    }
                }
                if(cameraMessage.isNotBlank())Text(cameraMessage,style=MaterialTheme.typography.bodySmall,textAlign=TextAlign.Center)
                if(active&&!permissionPending)TextButton(onClick={
                    cameraRequested=!cameraEnabled
                    if(cameraEnabled){cameraEnabled=false;cameraMessage="Camera off"}else{cameraMessage="";request()}
                }){Text(if(cameraEnabled)"Turn camera off" else "Turn camera on")}
                // The heartbeat itself reflects live audio energy.
                if(state.text.isNotBlank())Text(state.text.takeLast(250),style=MaterialTheme.typography.bodyMedium,textAlign=TextAlign.Center)
                if(state.phase !in setOf("Listening","Processing speech","Speaking","Connecting","Reconnecting") && !permissionPending)
                    TextButton(onClick={session?.stop();session=null;request()}){Text("Call again")}
                if(proposal!=null && onTask!=null){
                    Text("Task for "+mode)
                    Text(proposal,style=MaterialTheme.typography.bodyMedium)
                    if(taskError.isNotBlank())Text(taskError,color=MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        TextButton(onClick={call?.dismissTask();taskError=""}){Text("Discard")}
                        Button(onClick={
                            if(onTask(proposal)){session?.stop();close()}
                            else taskError="Finish the current task first"
                        }){Text("Run task")}
                    }
                }
                Button(onClick={session?.stop();close()}){Text(if(state.phase in setOf("Listening","Speaking","Connecting","Reconnecting","Processing speech"))"End call" else "Continue in text")}
            }
        }
    }
}
