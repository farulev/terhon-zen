package com.phoneuse.organism

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.phoneuse.app.AuthMode
import com.phoneuse.app.CompatibleEndpoints
import com.phoneuse.app.ModelProviders
import com.phoneuse.app.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** User-initiated read-only diagnostics. Never transmits chat messages or device screen content. */
@Composable
fun ConnectionStatus(settings: SettingsStore, http: OkHttpClient) {
    val scope = rememberCoroutineScope()
    var web by remember { mutableStateOf("Not checked") }
    var endpoint by remember { mutableStateOf("Not checked") }
    var catalogue by remember { mutableStateOf(emptyList<String>()) }
    var checkingWeb by remember { mutableStateOf(false) }
    var checkingEndpoint by remember { mutableStateOf(false) }
    val client = remember(http) { http.newBuilder().callTimeout(12, TimeUnit.SECONDS).build() }
    Column(Modifier.padding(12.dp)) {
        Text("Terhon server: $web")
        TextButton(enabled = !checkingWeb, onClick = {
            checkingWeb = true
            scope.launch {
                try {
                    val models = withContext(Dispatchers.IO) {
                        val request = Request.Builder().url("https://terhon.com/api/app/config").get().build()
                        client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) error("HTTP ${response.code}")
                            val body = response.body?.string() ?: error("No response")
                            val config = JSONObject(body)
                            val list = config.getJSONArray("models")
                            (0 until list.length()).map { i ->
                                val model = list.getJSONObject(i)
                                "${model.getString("name")} (${model.getLong("bytes") / 1_000_000} MB)"
                            }
                        }
                    }
                    catalogue = models
                    web = "Configuration API reachable; chat not tested"
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    web = "Unavailable or invalid response"
                    catalogue = emptyList()
                } finally { checkingWeb = false }
            }
        }) { Text("Check Terhon server") }
        Text("Laptop / custom model server: $endpoint")
        TextButton(enabled = !checkingEndpoint, onClick = {
            checkingEndpoint = true
            scope.launch {
                try {
                    val base = settings.compatibleBaseUrl.first()
                    if (base.isBlank()) {
                        endpoint = "No address configured. Select Server / local below."
                    } else {
                        val key = settings.providerKey(AuthMode.COMPATIBLE).first()
                        val models = ModelProviders.listModels(AuthMode.COMPATIBLE, key, client, base)
                        endpoint = if (models.isEmpty()) "Reachable; no chat models listed"
                        else "Reachable; ${models.size} chat model(s) listed. Inference not tested."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    endpoint = "Connection or authorization failed"
                } finally { checkingEndpoint = false }
            }
        }) { Text("Check configured endpoint") }
        Text("On-device inference: embedded engine not installed in this build. Localhost requires a separate compatible engine.")
        if (catalogue.isNotEmpty()) {
            Text("Official Terhon offline model catalogue (not installed):")
            catalogue.forEach { Text(it) }
        }
        Text("Cloud providers, including Claude, are optional. No automatic cloud fallback.")
    }
}
