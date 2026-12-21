package com.phoneuse.organism

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Settings > Offline knowledge (alpha113): built-in Kiwix engine, archives, downloads and a search test. */
@Composable
fun OfflineKnowledgeStatus() {
    val context = LocalContext.current
    val c = pu
    val scope = rememberCoroutineScope()
    val engine = remember { KiwixLibrary.nativeReady(context) }
    var installed by remember { mutableStateOf<List<KiwixLibrary.LocalZim>>(emptyList()) }
    var remote by remember { mutableStateOf<List<KiwixLibrary.RemoteZim>?>(null) }
    var remoteError by remember { mutableStateOf<String?>(null) }
    var dl by remember { mutableStateOf(KiwixLibrary.downloadState(context)) }
    var mobile by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<KiwixLibrary.Hit>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload) { installed = runCatching { KiwixLibrary.installed(context) }.getOrDefault(emptyList()) }
    LaunchedEffect(Unit) {
        while (true) {
            val before = dl.active
            dl = KiwixLibrary.downloadState(context)
            if (before && !dl.active) reload++
            delay(if (dl.active) 1500 else 5000)
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            KiwixLibrary.addPicked(context, uri)
            reload++
        }
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Search offline with Kiwix", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
        Text(
            "When there is no internet, Terhon searches your offline Wikipedia (ZIM archives) and answers from it. " +
                "Works with or without the offline model.", fontSize = 13.sp, color = c.text2,
        )
        if (!engine) {
            Text("The built-in Kiwix engine is not available on this processor (64-bit phones only). You can still open the Kiwix app.", fontSize = 13.sp, color = c.danger)
        }
        Text("On this phone", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text)
        if (installed.isEmpty()) Text(if (engine) "No offline library yet. Download one below." else "None", fontSize = 13.sp, color = c.text2)
        installed.forEach { z ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(z.title, fontSize = 14.sp, color = c.text)
                    Text("%,d articles · %.1f GB".format(z.articles, z.sizeBytes / 1e9) + if (z.fulltext) " · full-text" else " · titles only", fontSize = 12.sp, color = c.text2)
                }
                TextButton(onClick = { scope.launch { KiwixLibrary.remove(context, z.name); reload++ } }) { Text("Remove", color = c.danger) }
            }
        }
        if (dl.active) {
            Text("Downloading " + dl.title + if (dl.percent >= 0) " · ${dl.percent}%" else "", fontSize = 13.sp, color = c.text)
            if (dl.percent >= 0) LinearProgressIndicator(progress = { dl.percent / 100f }, modifier = Modifier.fillMaxWidth(), color = c.text, trackColor = c.line)
            else LinearProgressIndicator(Modifier.fillMaxWidth(), color = c.text, trackColor = c.line)
            TextButton(onClick = { KiwixLibrary.cancelDownload(context); dl = KiwixLibrary.downloadState(context) }) { Text("Cancel download", color = c.text) }
        } else if (dl.failed) Text("The last download failed. Check storage and connection.", fontSize = 13.sp, color = c.danger)

        if (engine) {
            HorizontalDivider(color = c.line)
            Text("Download an offline library", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Allow mobile data", Modifier.weight(1f), fontSize = 14.sp, color = c.text)
                Switch(checked = mobile, onCheckedChange = { mobile = it })
            }
            val list = remote
            if (list == null) {
                OutlinedButton(onClick = {
                    remoteError = null
                    scope.launch {
                        try { remote = KiwixLibrary.remoteCatalog() }
                        catch (e: CancellationException) { throw e }
                        catch (_: Exception) { remoteError = "Could not load the Kiwix catalogue. Connect to the internet and try again." }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Show available libraries", color = c.text) }
                remoteError?.let { Text(it, fontSize = 13.sp, color = c.danger) }
            } else list.forEach { z ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(z.item.title, fontSize = 14.sp, color = c.text)
                        Text(z.file + " · " + z.size, fontSize = 11.5.sp, color = c.text2)
                    }
                    TextButton(enabled = !dl.active, onClick = {
                        runCatching { KiwixLibrary.download(context, z, mobile) }
                            .onFailure { Toast.makeText(context, "Could not start the download", Toast.LENGTH_SHORT).show() }
                        dl = KiwixLibrary.downloadState(context)
                    }) { Text("Download", color = c.text, fontWeight = FontWeight.SemiBold) }
                }
            }
            OutlinedButton(onClick = { runCatching { picker.launch(arrayOf("application/octet-stream", "application/x-zim", "*/*")) } }, modifier = Modifier.fillMaxWidth()) {
                Text("Add a ZIM file from this phone", color = c.text)
            }
            if (installed.isNotEmpty()) {
                HorizontalDivider(color = c.line)
                Text("Try an offline search", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                OutlinedTextField(query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("Search, e.g. Cello") })
                Button(enabled = query.isNotBlank() && !searching, onClick = {
                    searching = true
                    scope.launch { results = runCatching { KiwixLibrary.search(context, query, 3, 300) }.getOrDefault(emptyList()); searching = false }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (searching) "Searching..." else "Search offline") }
                results?.let { r ->
                    if (r.isEmpty()) Text("Nothing found in the offline library.", fontSize = 13.sp, color = c.text2)
                    r.forEach { h ->
                        Text(h.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                        Text(h.text, fontSize = 12.5.sp, color = c.text2, maxLines = 4)
                    }
                }
            }
        }
        if (OfflineKnowledge.available(context) || OfflineKnowledge.wikiMedAvailable(context)) {
            HorizontalDivider(color = c.line)
            if (OfflineKnowledge.available(context)) TextButton(onClick = { OfflineKnowledge.open(context) }) { Text("Open the Kiwix app", color = c.text) }
            if (OfflineKnowledge.wikiMedAvailable(context)) TextButton(onClick = { OfflineKnowledge.openWikiMed(context) }) { Text("Open WikiMed", color = c.text) }
        }
    }
}
