package com.phoneuse.ui.voice

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Sound control drawn as the Terhon logo itself (the real HeartbeatLogo mark), 52 dp, with a play triangle
 *  (silent) or pause bars (playing) in the centre. While playing it breathes slowly; while silent it dims. */
@Composable
fun SoundOrb(playing: Boolean, soundName: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pulse = rememberInfiniteTransition(label = "orb")
    val breath by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val b = if (playing) breath else 0f
    Box(
        modifier.size(52.dp).scale(0.93f + 0.07f * b).clip(CircleShape) // never larger than the old 52 dp circle
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (playing) "Pause ambient sound: $soundName" else "Play ambient sound: $soundName" },
        contentAlignment = Alignment.Center,
    ) {
        HeartbeatLogo(if (playing) "Idle" else "Unavailable", modifier = Modifier.size(52.dp))
        Canvas(Modifier.size(52.dp)) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension
            // dark disc keeps the glyph readable on top of the amber mark
            drawCircle(Color.Black.copy(alpha = 0.88f), r * 0.20f, c)
            drawCircle(Color(0xFFF69915).copy(alpha = if (playing) 0.55f + 0.35f * b else 0.45f), r * 0.20f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = r * 0.018f))
            val g = Color(0xFFFFE2B0)
            if (playing) {
                val w = r * 0.055f; val h = r * 0.20f; val gap = r * 0.05f
                drawRoundRect(g, Offset(c.x - gap / 2 - w, c.y - h / 2), Size(w, h), CornerRadius(w / 2))
                drawRoundRect(g, Offset(c.x + gap / 2, c.y - h / 2), Size(w, h), CornerRadius(w / 2))
            } else {
                val s = r * 0.21f
                val p = Path().apply {
                    moveTo(c.x - s * 0.32f, c.y - s * 0.5f); lineTo(c.x + s * 0.55f, c.y); lineTo(c.x - s * 0.32f, c.y + s * 0.5f); close()
                }
                drawPath(p, g)
            }
        }
    }
}
