package com.phoneuse.organism

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun OrganismStatus() {
    val context = LocalContext.current
    val current by OrganismRuntime.state.collectAsState()
    LaunchedEffect(context) {
        while (true) {
            OrganismRuntime.sample(context)
            delay(10_000)
        }
    }
    Column(Modifier.padding(12.dp)) {
        val s = current
        Text("Homeostasis: " + (s?.mode?.name ?: "Measuring"))
        if (s != null) {
            val v = s.vitals
            Text("Battery: " + (if (v.batteryPercent < 0) "unknown" else "${v.batteryPercent}%"))
            Text("Thermal status: ${v.thermalStatus} | Memory pressure: ${v.lowMemory}")
            Text("Network validated: ${v.online} | Accessibility: ${v.accessibility}")
            Text("Optional work: " + if (s.deferOptionalWork) "deferred" else "available")
        }
    }
}
