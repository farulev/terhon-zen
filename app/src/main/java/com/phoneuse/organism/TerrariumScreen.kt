package com.phoneuse.organism

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Native Terrarium (alpha113): the same public live feed as https://terhon.com/terrarium (GET /api/terrarium),
 * polled every few seconds while the screen is open. Read only, no account needed, nothing is sent but the language.
 */
object TerrariumFeed {
    data class Line(val id: String, val ts: Long, val role: String, val to: String?, val kind: String, val text: String, val live: Boolean)
    data class Snapshot(val awake: Int = 0, val agents: Int = 0, val lines6h: Int = 0, val notes: Int = 0, val signalsToday: Int = 0,
                        val councilsToday: Int = 0, val queued: Int = 0, val lines: List<Line> = emptyList())
    private val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).callTimeout(15, TimeUnit.SECONDS).build()

    fun parse(body: String): Snapshot {
        val o = JSONObject(body)
        val s = o.optJSONObject("stats") ?: JSONObject()
        val arr = o.optJSONArray("lines")
        val lines = buildList {
            if (arr != null) for (i in 0 until arr.length()) {
                val l = arr.optJSONObject(i) ?: continue
                val text = l.optString("text").trim()
                if (text.isEmpty()) continue
                add(Line(l.optString("id", i.toString()), l.optLong("ts"), l.optString("role", "agent"),
                    l.optString("to").takeIf { it.isNotBlank() && it != "null" }, l.optString("kind"), text.take(600), l.optBoolean("live")))
            }
        }
        return Snapshot(s.optInt("awake"), s.optInt("agents"), s.optInt("lines6h"), s.optInt("notes"), s.optInt("signals_today"),
            s.optInt("councils_today"), s.optInt("queued"), lines.sortedByDescending { it.ts })
    }

    suspend fun fetch(lang: String): Snapshot = withContext(Dispatchers.IO) {
        val loc = lang.takeIf { it in setOf("en", "ru", "zh", "ko") } ?: "en"
        val req = Request.Builder().url("https://terhon.com/api/terrarium?loc=$loc").header("Accept", "application/json").build()
        http.newCall(req).execute().use { r ->
            check(r.isSuccessful) { "HTTP " + r.code }
            parse(r.body.string())
        }
    }
}

private fun roleColor(role: String): Color = when (role.lowercase()) {
    "scout" -> Color(0xFF2E7D32)
    "writer" -> Color(0xFF1565C0)
    "critic" -> Color(0xFFC62828)
    "sender" -> Color(0xFF6A1B9A)
    "immune" -> Color(0xFF00838F)
    "model" -> Color(0xFFEF6C00)
    "council" -> Color(0xFF4E342E)
    else -> Color(0xFF546E7A)
}

private fun ago(ts: Long): String {
    if (ts <= 0) return ""
    val s = (System.currentTimeMillis() / 1000 - ts).coerceAtLeast(0)
    return when {
        s < 60 -> "${s}s ago"
        s < 3600 -> "${s / 60}m ago"
        else -> "${s / 3600}h ago"
    }
}

@Composable
fun TerrariumScreen(onClose: () -> Unit) {
    val c = pu
    val context = LocalContext.current
    var snap by remember { mutableStateOf<TerrariumFeed.Snapshot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val lang = remember { java.util.Locale.getDefault().language }
    LaunchedEffect(Unit) {
        while (true) {
            try { snap = TerrariumFeed.fetch(lang); error = null }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = if (OfflineModels.internetAvailable(context)) "Terrarium is not answering. Retrying..." else "No internet. The Terrarium is live only online." }
            delay(4000)
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(c.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("Close", color = c.text) }
                Text("The Terrarium", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.text)
                val live = error == null && snap != null
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (live) Color(0xFF2EAD4B) else c.textSub))
                Spacer(Modifier.width(6.dp))
                Text(if (live) "Live" else "...", fontSize = 13.sp, color = c.text)
                Spacer(Modifier.width(12.dp))
            }
            Text("Agents live real work, updates every few seconds", Modifier.padding(horizontal = 20.dp), fontSize = 13.5.sp, color = c.text2)
            val s = snap
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("organisms awake now", s?.awake, Modifier.weight(1f))
                StatTile("agents thinking now", s?.agents, Modifier.weight(1f))
                StatTile("lines in the last 6 hours", s?.lines6h, Modifier.weight(1f))
            }
            error?.let { Text(it, Modifier.padding(horizontal = 20.dp), fontSize = 13.sp, color = c.danger) }
            if (s == null && error == null) Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.text) }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(s?.lines.orEmpty(), key = { it.id }) { l -> FeedLine(l) }
            }
            TextButton(onClick = { openUrl(context, "https://terhon.com/terrarium") }, modifier = Modifier.fillMaxWidth()) {
                Text("Listen with sound on terhon.com", color = c.text)
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int?, modifier: Modifier) {
    val c = pu
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(12.dp)) {
        Text(value?.toString() ?: "...", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = c.text)
        Text(label, fontSize = 11.5.sp, lineHeight = 14.sp, color = c.text2)
    }
}

@Composable
private fun FeedLine(l: TerrariumFeed.Line) {
    val c = pu
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, if (l.live) c.accent else c.line, shape).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(6.dp)).background(roleColor(l.role)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                Text(l.role.replaceFirstChar { it.uppercase() }, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            l.to?.let { Text("  to " + it, fontSize = 12.sp, color = c.text2) }
            Spacer(Modifier.weight(1f))
            if (l.live) Text("now  ", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c.accentText)
            Text(ago(l.ts), fontSize = 11.5.sp, color = c.textSub)
        }
        Spacer(Modifier.height(6.dp))
        Text(l.text, fontSize = 14.sp, lineHeight = 19.sp, color = c.text)
    }
}
