package com.phoneuse.organism

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.phoneuse.app.AppGraph
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object OrganismProfiles {
    private fun prefs(c: Context) = c.getSharedPreferences("terhon_metabolic_profile", Context.MODE_PRIVATE)
    fun get(c: Context): MetabolicPolicy.Profile = runCatching {
        MetabolicPolicy.Profile.valueOf(prefs(c).getString("profile", "ADAPTIVE") ?: "ADAPTIVE")
    }.getOrDefault(MetabolicPolicy.Profile.ADAPTIVE)
    fun set(c: Context, profile: MetabolicPolicy.Profile) {
        prefs(c).edit().putString("profile", profile.name).apply()
    }
    fun optionalWork(c: Context): Boolean =
        MetabolicPolicy.allowOptionalWork(get(c), OrganismRuntime.sample(c))
}

/** Digital reproduction: the organism passes on a copy of itself (the installed APK) or a link to it. */
object Reproduction {
    const val DOWNLOAD_URL = "https://github.com/farulev/terhon-site/releases/latest/download/terhon-zen-latest.apk"

    /** Copies the installed APK into the shareable cache folder. Split installs (Play) have no single APK. */
    suspend fun prepareApk(c: Context): File = withContext(Dispatchers.IO) {
        val info = c.applicationInfo
        check(info.splitSourceDirs.isNullOrEmpty()) { "This installation uses split APKs; a single APK can't be shared. Send the download link instead." }
        val source = File(info.sourceDir)
        check(source.isFile) { "Installed APK is not available." }
        val dir = File(c.cacheDir, "reproduction").apply { mkdirs() }
        val version = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "latest"
        val out = File(dir, "Terhon-Zen-$version.apk")
        if (!(out.isFile && out.length() == source.length())) source.copyTo(out, overwrite = true)
        out
    }

    /** Shares the APK file itself (Quick Share, Telegram, WhatsApp, Bluetooth, an email app...). */
    fun shareApk(ui: Context, apk: File) {
        val uri = FileProvider.getUriForFile(ui, ui.packageName + ".attachments", apk)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_SUBJECT, "Terhon Zen for Android")
            putExtra(Intent.EXTRA_TEXT, "Terhon Zen — Offline Meditation & AI (APK). Download link: $DOWNLOAD_URL")
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri("Terhon APK", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ui.startActivity(Intent.createChooser(send, "Send Terhon Zen APK"))
    }

    /** Email with the official download link: always fits in a mailbox, unlike a ~250 MB attachment. */
    fun emailLink(ui: Context) {
        val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_SUBJECT, "Terhon for Android")
            putExtra(Intent.EXTRA_TEXT, "Hi! Here is Terhon, an AI assistant that works online and offline.\n\nDownload for Android: $DOWNLOAD_URL\n\nOfficial website: https://terhon.com")
        }
        ui.startActivity(Intent.createChooser(mail, "Email the download link"))
    }
}

private enum class Health { GOOD, WARN, BAD, OFF }

@Composable
private fun healthColor(h: Health): Color = when (h) {
    Health.GOOD -> Color(0xFF2EAD4B)
    Health.WARN -> Color(0xFFF69915)
    Health.BAD -> Color(0xFFD93025)
    Health.OFF -> pu.textSub
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    val c = pu
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun VitalTile(system: String, value: String, health: Health, modifier: Modifier) {
    val c = pu
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).background(c.bg).border(1.dp, c.lineSoft, shape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(healthColor(health)))
            Spacer(Modifier.width(6.dp))
            Text(system, fontSize = 11.5.sp, color = c.text2, maxLines = 1)
        }
        Text(value, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 2)
    }
}

@Composable
fun OrganismSystemsPanel() {
    val uiContext = LocalContext.current
    val context = uiContext.applicationContext
    val c = pu
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(OrganismProfiles.get(context)) }
    val state by OrganismRuntime.state.collectAsState()
    val running by AppGraph.runner.running.collectAsState()
    LaunchedEffect(context, profile) {
        while (true) {
            val s = OrganismRuntime.sample(context)
            delay(MetabolicPolicy.samplingIntervalMs(profile, s))
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Heart: overall homeostasis.
        Card {
            val mode = state?.mode
            val h = when (mode) {
                Homeostasis.Mode.NORMAL -> Health.GOOD
                Homeostasis.Mode.CONSERVE, Homeostasis.Mode.RECOVERY -> Health.WARN
                Homeostasis.Mode.DEGRADED -> Health.BAD
                null -> Health.OFF
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.phoneuse.ui.voice.HeartbeatLogo(if (running) "Working" else "Idle", modifier = Modifier.size(52.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Homeostasis", fontSize = 12.5.sp, color = c.text2)
                    Text(when (mode) {
                        Homeostasis.Mode.NORMAL -> "Balanced"
                        Homeostasis.Mode.CONSERVE -> "Conserving energy"
                        Homeostasis.Mode.DEGRADED -> "Under stress"
                        Homeostasis.Mode.RECOVERY -> "Recovering"
                        null -> "Measuring..."
                    }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.text)
                }
                Box(Modifier.size(12.dp).clip(CircleShape).background(healthColor(h)))
            }
            Text("Live vital signs of this phone. Measured only while this page is open or a task starts; no background service.", fontSize = 12.5.sp, color = c.text2)
        }

        state?.let { s ->
            val v = s.vitals
            Card {
                Text("Systems", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                val tiles = listOf(
                    Triple("Metabolism", (if (v.batteryPercent < 0) "Battery unknown" else "Battery ${v.batteryPercent}%") + if (v.charging) ", charging" else "",
                        when { v.charging || v.batteryPercent >= 40 -> Health.GOOD; v.batteryPercent in 0..15 -> Health.BAD; else -> Health.WARN }),
                    Triple("Respiration", if (v.online) "Online" else "Offline", if (v.online) Health.GOOD else Health.WARN),
                    Triple("Nervous system", if (running) "Task running" else "Idle", if (running) Health.WARN else Health.GOOD),
                    Triple("Motor", if (v.accessibility) "Phone control on" else "Phone control off", if (v.accessibility) Health.GOOD else Health.OFF),
                    Triple("Immune", "Heat " + thermal(v.thermalStatus) + (if (v.lowMemory) ", low memory" else ""),
                        when { v.thermalStatus >= 3 || v.lowMemory -> Health.BAD; v.thermalStatus >= 1 -> Health.WARN; else -> Health.GOOD }),
                    Triple("Endocrine", if (MetabolicPolicy.allowOptionalWork(profile, s)) "Helpers allowed" else "Helpers paused",
                        if (MetabolicPolicy.allowOptionalWork(profile, s)) Health.GOOD else Health.WARN),
                )
                tiles.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (name, value, h) -> VitalTile(name, value, h, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text("Reasoning budget: " + MetabolicPolicy.candidateBudget(profile, s) + " candidate answer(s) per question" + if (v.powerSave) " · battery saver on" else "",
                    fontSize = 12.5.sp, color = c.text2)
            }
        }

        Card {
            Text("Metabolic profile", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            MetabolicPolicy.Profile.entries.forEach { p ->
                val selected = profile == p
                val shape = RoundedCornerShape(12.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape)
                        .background(if (selected) c.bubble else Color.Transparent)
                        .border(1.dp, if (selected) c.text else c.lineSoft, shape)
                        .clickable(role = Role.RadioButton) { OrganismProfiles.set(context, p); profile = p }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(when (p) {
                            MetabolicPolicy.Profile.ADAPTIVE -> "Adaptive"
                            MetabolicPolicy.Profile.ECONOMY -> "Economy"
                            MetabolicPolicy.Profile.PERFORMANCE -> "Performance"
                        }, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = c.text)
                        Text(when (p) {
                            MetabolicPolicy.Profile.ADAPTIVE -> "Helpers run when the battery and heat allow"
                            MetabolicPolicy.Profile.ECONOMY -> "Saves battery: no optional helpers, main tasks still work"
                            MetabolicPolicy.Profile.PERFORMANCE -> "Faster vital checks and helpers whenever healthy"
                        }, fontSize = 12.5.sp, color = c.text2)
                    }
                    if (selected) Text("✓", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.text)
                }
            }
        }

        Card {
            Text("Digital reproduction", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            Text("Terhon can pass a copy of itself to another phone: the APK file of this app. Your account, chats and files are never included.",
                fontSize = 12.5.sp, color = c.text2)
            Button(
                enabled = !sharing,
                onClick = {
                    sharing = true
                    scope.launch {
                        try { Reproduction.shareApk(uiContext, Reproduction.prepareApk(context)) }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { Toast.makeText(uiContext, e.message ?: "Unable to share the APK", Toast.LENGTH_LONG).show() }
                        finally { sharing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) { Text(if (sharing) "Preparing the APK..." else "Send the APK with another app") }
            OutlinedButton(
                onClick = { runCatching { Reproduction.emailLink(uiContext) }.onFailure { Toast.makeText(uiContext, "No email app found", Toast.LENGTH_SHORT).show() } },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            ) { Text("Email APK link", color = c.text) }
            Text("The APK is about 250 MB. \"Send the APK\" opens the Android share sheet (Quick Share, Telegram, Bluetooth, Drive...). \"Email APK link\" sends only the download link.",
                fontSize = 11.5.sp, color = c.textSub)
        }
    }
}

private fun thermal(status: Int): String = when (status) {
    -1 -> "unknown"
    0 -> "normal"
    1 -> "light"
    2 -> "moderate"
    3 -> "severe"
    else -> "critical"
}


/** Compact live card for the Organism tab; opens the full organism page (vitals, profile, reproduction). */
@Composable
fun OrganismHomeCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val c = pu
    var open by remember { mutableStateOf(false) }
    val state by OrganismRuntime.state.collectAsState()
    LaunchedEffect(Unit) { while (true) { OrganismRuntime.sample(context); delay(15_000) } }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().widthIn(max = 520.dp).clip(shape).background(c.surface).border(1.dp, c.line, shape)
            .clickable(role = Role.Button) { open = true }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val s = state
        val h = when (s?.mode) { Homeostasis.Mode.NORMAL -> Health.GOOD; Homeostasis.Mode.DEGRADED -> Health.BAD; null -> Health.OFF; else -> Health.WARN }
        Box(Modifier.size(10.dp).clip(CircleShape).background(healthColor(h)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Organism " + when (s?.mode) { Homeostasis.Mode.NORMAL -> "balanced"; Homeostasis.Mode.CONSERVE -> "conserving energy"; Homeostasis.Mode.DEGRADED -> "under stress"; Homeostasis.Mode.RECOVERY -> "recovering"; null -> "waking up" },
                fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            if (s != null) {
                val v = s.vitals
                Text((if (v.batteryPercent >= 0) "Battery ${v.batteryPercent}%" else "Battery ?") + " · " + (if (v.online) "online" else "offline") + " · phone control " + (if (v.accessibility) "on" else "off"),
                    fontSize = 12.5.sp, color = c.text2)
            }
        }
        Text("Open ›", fontSize = 13.sp, color = c.text)
    }
    if (open) androidx.compose.ui.window.Dialog(onDismissRequest = { open = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(c.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { open = false }) { Text("Close", color = c.text) }
                Text("Organism", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.text)
            }
            Column(Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                OrganismSystemsPanel()
            }
        }
    }
}
