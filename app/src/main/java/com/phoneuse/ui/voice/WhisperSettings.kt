package com.phoneuse.ui.voice

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.phoneuse.ui.theme.pu
import com.phoneuse.voice.FastVoicePolicy
import com.phoneuse.voice.VoiceMode
import com.phoneuse.voice.VoiceLanguagePacks
import com.phoneuse.voice.SpeechLanguages
import kotlinx.coroutines.launch

@Composable
fun WhisperSettings() {
    val context=LocalContext.current
    val c=pu
    var mode by remember { mutableStateOf(FastVoicePolicy.mode(context)) }
    var strict by remember { mutableStateOf(FastVoicePolicy.strictVoice(context)) }
    var packs by remember { mutableStateOf<VoiceLanguagePacks.Status?>(null) }
    var status by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Fast voice input (recommended)",color=c.text)
        Text("Android speech recognition shows words while you speak. Online it can use the Google speech service; offline it prefers the on-device recognizer and installed language packs. Accuracy and speed depend on the device.",color=c.textSub)
        Text("AI model mode and microphone mode are independent. Fast speech may use Google online even when the Terhon AI model is offline. Enable the switch below to keep speech strictly on-device.",color=c.textSub)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text("Strictly offline voice",Modifier.weight(1f),color=c.text)
            Switch(checked=strict,onCheckedChange={strict=it;FastVoicePolicy.setStrictVoice(context,it)})
        }
        TextButton(onClick={scope.launch{
            status="Checking Android language packs..."
            packs=runCatching{VoiceLanguagePacks.status(context,"en-US")}.getOrNull()
            status=packs?.let{"Installed: "+it.installed.joinToString().ifBlank{"none"}+"; pending: "+it.pending.joinToString().ifBlank{"none"}} ?: "The local recognizer did not report language support."
        }}){Text("Check offline speech languages")}
        if(status.isNotBlank())Text(status,color=c.textSub)
        for(tag in SpeechLanguages.supported){
            TextButton(onClick={
                status=if(runCatching{VoiceLanguagePacks.download(context,tag)}.getOrDefault(false))
                    "Android download requested for $tag. Check languages again after it completes."
                    else "Offline language download unavailable for $tag."
            }){Text("Download speech pack: $tag")}
        }
        Text("After speech ends, wait up to 2 seconds for final text. Unfinished words remain a draft, not an automatic command.",color=c.textSub)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text("Use local Whisper instead (slow)",Modifier.weight(1f),color=c.text)
            Switch(checked=mode==VoiceMode.LOCAL_WHISPER,onCheckedChange={
                mode=if(it)VoiceMode.LOCAL_WHISPER else VoiceMode.FAST
                FastVoicePolicy.setMode(context,mode)
            })
        }
        Text("Whisper runs entirely on the phone without internet or credits. Use only if fast recognition cannot recognize the language. It may take tens of seconds.",color=c.textSub)
    }
}
