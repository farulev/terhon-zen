package com.phoneuse.ui.chat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.phoneuse.R
import com.phoneuse.ui.theme.DarkPu
import com.phoneuse.ui.theme.LocalPu
import com.phoneuse.ui.theme.pu
import com.phoneuse.ui.voice.OrganismSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** alpha117 (GB-91): nature scenes behind the Brain home, one per ambient sound (CC0, see LICENSES/images.md).
 *  Swipe up on the Brain home shows the scene, swipe down returns to the dark look; the choice is remembered. */
object SceneImages {
    /** Same order as OrganismSound.SOUNDS. */
    val RES = intArrayOf(
        R.drawable.scene_organism, R.drawable.scene_bowl, R.drawable.scene_bell, R.drawable.scene_rain,
        R.drawable.scene_pink, R.drawable.scene_white, R.drawable.scene_cafe, R.drawable.scene_storm,
        R.drawable.scene_ocean, R.drawable.scene_fire, R.drawable.scene_forest, R.drawable.scene_stream, R.drawable.scene_brown,
        // 13..20: Science-backed DSP soundscapes paired with fitting meditative visuals
        R.drawable.scene_organism, R.drawable.scene_stream, R.drawable.scene_bell, R.drawable.scene_pink,
        R.drawable.scene_brown, R.drawable.scene_bowl, R.drawable.scene_ocean, R.drawable.scene_forest)
    fun res(i: Int) = RES[i.coerceIn(0, RES.size - 1)]
    private val cache = object : android.util.LruCache<Int, ImageBitmap>(4) {}

    /** A small, strongly blurred copy of a scene (decoded at 1/8 and box-blurred three times), drawn scaled up under the
     *  frosted-glass elements. Done once per scene on a background thread, so the glass costs nothing per frame and
     *  looks the same on every Android version. */
    fun blurred(c: Context, i: Int): ImageBitmap? {
        cache.get(i)?.let { return it }
        val opts = BitmapFactory.Options().apply { inSampleSize = 8; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val src = runCatching { BitmapFactory.decodeResource(c.resources, res(i), opts) }.getOrNull() ?: return null
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        repeat(3) { boxBlur(px, w, h, 6) }
        val out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
        cache.put(i, out); return out
    }

    private fun boxBlur(p: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(p.size)
        pass(p, tmp, w, h, r, true); pass(tmp, p, w, h, r, false)
    }
    private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val n = if (horizontal) w else h; val lines = if (horizontal) h else w
        for (l in 0 until lines) {
            var rs = 0; var gs = 0; var bs = 0
            fun at(k: Int): Int { val kk = k.coerceIn(0, n - 1); return if (horizontal) src[l * w + kk] else src[kk * w + l] }
            for (k in -r..r) { val v = at(k); rs += (v shr 16) and 255; gs += (v shr 8) and 255; bs += v and 255 }
            val d = 2 * r + 1
            for (k in 0 until n) {
                val idx = if (horizontal) l * w + k else k * w + l
                dst[idx] = (0xFF shl 24) or ((rs / d) shl 16) or ((gs / d) shl 8) or (bs / d)
                val a = at(k - r); val b = at(k + r + 1)
                rs += ((b shr 16) and 255) - ((a shr 16) and 255); gs += ((b shr 8) and 255) - ((a shr 8) and 255); bs += (b and 255) - (a and 255)
            }
        }
    }
}

/** What the glass needs: the blurred scene and where the scene box sits on screen. Null = normal dark look. */
class SceneState(val blurred: ImageBitmap?, val origin: Offset, val size: IntSize)
val LocalScene = compositionLocalOf<SceneState?> { null }

/** Palette while a scene is shown: dark text colours, see-through surfaces. */
val GlassPu = DarkPu.copy(
    bg = Color.Transparent, surface = Color(0x1FFFFFFF), line = Color(0x52FFFFFF), lineSoft = Color(0x33FFFFFF),
    inputBorder = Color(0x5CFFFFFF), bubble = Color(0x40000000), primary = Color(0x40FFFFFF), chip = Color(0x26FFFFFF),
    segmentBg = Color(0x26000000), segmentOn = Color(0x40FFFFFF), sunken = Color(0x33000000))

private val SceneScheme = darkColorScheme(
    primary = Color.White, onPrimary = Color.Black, surface = Color.Transparent, onSurface = Color.White,
    background = Color.Transparent, onBackground = Color.White, outline = Color(0x66FFFFFF), onSurfaceVariant = Color(0xE6FFFFFF))

private fun DrawScope.drawCover(img: ImageBitmap, box: IntSize, shift: Offset) {
    val s = maxOf(box.width / img.width.toFloat(), box.height / img.height.toFloat())
    val dw = (img.width * s).toInt(); val dh = (img.height * s).toInt()
    drawImage(img, srcOffset = IntOffset.Zero, srcSize = IntSize(img.width, img.height),
        dstOffset = IntOffset(((box.width - dw) / 2 - shift.x).toInt(), ((box.height - dh) / 2 - shift.y).toInt()),
        dstSize = IntSize(dw, dh), filterQuality = FilterQuality.Low)
}

/** Frosted glass: the blurred scene behind this element, a dark-and-light tint for contrast and a thin light rim.
 *  Without a scene it changes nothing. */
fun Modifier.glass(shape: Shape): Modifier = composed {
    val s = LocalScene.current ?: return@composed this
    var pos by remember { mutableStateOf(Offset.Zero) }
    this.onGloballyPositioned { pos = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            val b = s.blurred
            if (b != null) drawCover(b, s.size, pos - s.origin) else drawRect(Color(0x66000000))
            drawRect(Color(0x59000000)); drawRect(Color(0x0FFFFFFF))
        }
        .border(0.8.dp, Color(0x47FFFFFF), shape)
}

/** Hosts the Brain screen: the crossfading scene and scrim behind it when [on], and the glass palette for its content. */
@Composable
fun SceneHost(on: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val idx = OrganismSound.scape(context)
    var last by remember { mutableStateOf(idx) }
    if (on) last = idx
    var origin by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val blurred by produceState<ImageBitmap?>(null, last, on) {
        if (on) value = withContext(Dispatchers.Default) { SceneImages.blurred(context.applicationContext, last) }
    }
    val alpha by animateFloatAsState(if (on) 1f else 0f, tween(650), label = "scene")
    Box(modifier.onGloballyPositioned { origin = it.positionInRoot(); size = it.size }) {
        if (alpha > 0.001f) {
            Crossfade(targetState = last, animationSpec = tween(900), modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }, label = "sceneFade") { i ->
                Image(painterResource(SceneImages.res(i)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            // Scrim: darker at the top (status, tabs) and the bottom (chips, input) so white text stays readable.
            Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }.background(Brush.verticalGradient(
                0f to Color(0xA6000000), 0.3f to Color(0x4D000000), 0.6f to Color(0x40000000), 1f to Color(0xBF000000))))
        }
        // One call path for both looks, so the content keeps its state when the scene is switched on or off.
        val state = if (on) SceneState(blurred, origin, size) else null
        val palette = if (on) GlassPu else pu
        val ink = if (on) Color.White else LocalContentColor.current
        val scheme = if (on) SceneScheme else MaterialTheme.colorScheme
        CompositionLocalProvider(LocalScene provides state, LocalPu provides palette, LocalContentColor provides ink) {
            MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) { content() }
        }
    }
}
