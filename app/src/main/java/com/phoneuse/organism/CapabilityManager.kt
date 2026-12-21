package com.phoneuse.organism

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Capability detection is not proof of installed language packs or successful call audio. */
internal object CapabilityManager {
    private const val PKG="com.google.android.as"
    private const val ACT="com.google.android.apps.miphone.aiai.captions.settingsui.settingsactivity.CaptionsSettingsActivity"
    data class Report(val device:String,val intelligence:Boolean,val captionSettings:Boolean,val pixelCandidate:Boolean)
    fun pixelCandidate(manufacturer:String,model:String):Boolean {
        if(!manufacturer.equals("Google",true))return false
        val match=Regex("""^Pixel\s+(\d+)""",RegexOption.IGNORE_CASE).find(model)?:return false
        return (match.groupValues[1].toIntOrNull()?:0)>=6
    }
    private fun direct()=Intent().setComponent(ComponentName(PKG,ACT))
    fun inspect(c:Context):Report {
        val installed=runCatching{c.packageManager.getApplicationInfo(PKG,0).enabled}.getOrDefault(false)
        val available=runCatching{direct().resolveActivity(c.packageManager)!=null}.getOrDefault(false)
        return Report(Build.MANUFACTURER+" "+Build.MODEL,installed,available,pixelCandidate(Build.MANUFACTURER,Build.MODEL))
    }
    fun openSettings(c:Context):Boolean {
        for(i in listOf(direct(),Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))){
            if(runCatching{c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}.isSuccess)return true
        }
        return false
    }
    fun openUpdate(c:Context):Boolean {
        for(i in listOf(Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+PKG)).setPackage("com.android.vending"),
            Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id="+PKG)))){
            if(runCatching{c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}.isSuccess)return true
        }
        return false
    }
}

@Composable
fun CapabilityPanel(refresh:Int=0){
    val c=LocalContext.current
    var tick by remember{mutableIntStateOf(0)}
    val report=remember(refresh,tick){CapabilityManager.inspect(c)}
    var error by remember{mutableStateOf("")}
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Terhon Smart Setup",style=MaterialTheme.typography.titleMedium)
        Text(report.device)
        Text("Android System Intelligence: "+if(report.intelligence)"Detected" else "Not detected")
        Text("Live Caption settings: "+if(report.captionSettings)"Detected" else "Check Accessibility settings")
        Text(if(report.pixelCandidate)"Pixel: typed call responses may be available." else "Typed call responses: device support unverified.")
        Text("Connect to Wi-Fi. In Live Caption, download the language pack, enable call captions and Type responses during calls if offered.")
        Text("Call captions and two-way AI calls are not verified. Terhon does not silently change system permissions or upload captions.")
        Button(onClick={error=if(CapabilityManager.openSettings(c))"" else "Could not open settings."}){Text("Set up Live Caption")}
        OutlinedButton(onClick={error=if(CapabilityManager.openUpdate(c))"" else "Update page unavailable."}){Text("Check system component update")}
        TextButton(onClick={tick++;error=""}){Text("Recheck device")}
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
    }
}

@Composable
fun CapabilityFirstRun(refresh:Int){
    val c=LocalContext.current
    val p=remember{c.getSharedPreferences("terhon_capabilities",Context.MODE_PRIVATE)}
    var show by remember{mutableStateOf(false)} // alpha114: no startup popup; the same panel lives in Settings > Devices and server
    // Always perform passive device detection on first launch, even if the user dismisses setup.
    LaunchedEffect(Unit){CapabilityManager.inspect(c)}
    if(show){
        fun close(){p.edit().putBoolean("intro100",true).apply();show=false}
        AlertDialog(onDismissRequest={close()},title={Text("Prepare AI calling")},
            text={CapabilityPanel(refresh)},
            confirmButton={TextButton(onClick={close()}){Text("Done")}},
            dismissButton={TextButton(onClick={close()}){Text("Later")}})
    }
}
