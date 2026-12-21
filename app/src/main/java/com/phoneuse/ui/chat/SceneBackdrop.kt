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
import kotlin.random.Random

/**
 * Pure Fisher-Yates bag shuffle over [count] unique items:
 * cycles through EVERY single unique photo before ever repeating, and never repeats the last
 * photo across bag reshuffles.
 */
class ScenePhotoBag(private val count: Int, private val rng: Random = Random.Default) {
    private val bag = ArrayDeque<Int>(count)
    private var lastShown = -1

    fun next(): Int {
        if (count <= 1) return 0
        if (bag.isEmpty()) refill()
        val picked = bag.removeFirst()
        lastShown = picked
        return picked
    }

    private fun refill() {
        val arr = IntArray(count) { it }
        for (i in count - 1 downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = arr[i]; arr[i] = arr[j]; arr[j] = tmp
        }
        if (count > 1 && arr[0] == lastShown) {
            val swap = 1 + rng.nextInt(count - 1)
            val tmp = arr[0]; arr[0] = arr[swap]; arr[swap] = tmp
        }
        bag.clear()
        for (v in arr) bag.addLast(v)
    }
}

/** 35 unique curated serene nature & zen scenes (CC0 / CC-BY / CC-BY-SA, see LICENSES/images.md). Zero duplicates. */
object SceneImages {
    val ALL_PHOTOS = intArrayOf(
        R.drawable.scene_organism,
        R.drawable.scene_bowl,
        R.drawable.scene_bell,
        R.drawable.scene_rain,
        R.drawable.scene_pink,
        R.drawable.scene_white,
        R.drawable.scene_cafe,
        R.drawable.scene_storm,
        R.drawable.scene_ocean,
        R.drawable.scene_fire,
        R.drawable.scene_forest,
        R.drawable.scene_stream,
        R.drawable.scene_brown,
        R.drawable.scene_moon,
        R.drawable.scene_fjord,
        R.drawable.scene_cosmos,
        R.drawable.scene_pine_fog,
        R.drawable.scene_canyon,
        R.drawable.scene_lantern,
        R.drawable.scene_bamboo,
        R.drawable.scene_sand_zen,
        R.drawable.scene_aurora,
        R.drawable.scene_lotus,
        R.drawable.scene_blossom,
        R.drawable.scene_mist_lake,
        R.drawable.scene_clouds,
        R.drawable.scene_desert_dusk,
        R.drawable.scene_glacier,
        R.drawable.scene_meadow,
        R.drawable.scene_moss,
        R.drawable.scene_pagoda,
        R.drawable.scene_river_autumn,
        R.drawable.scene_sunset_sea,
        R.drawable.scene_waterfall,
        R.drawable.scene_zen_tea,
    )

    val photoCount: Int get() = ALL_PHOTOS.size

    private val bag = ScenePhotoBag(ALL_PHOTOS.size)
    val activePhotoIndex = mutableIntStateOf(-1)

    fun currentPhotoIndex(defaultIdx: Int = 0): Int {
        if (activePhotoIndex.intValue < 0) {
            activePhotoIndex.intValue = bag.next()
        }
        return activePhotoIndex.intValue.coerceIn(0, ALL_PHOTOS.lastIndex)
    }

    /** Advances to the next unique photo in the Fisher-Yates bag (zero repeats until all 35 have appeared). */
    fun nextUniquePhoto(): Int {
        val next = bag.next()
        activePhotoIndex.intValue = next
        return next
    }

    fun res(i: Int) = ALL_PHOTOS[i.coerceIn(0, ALL_PHOTOS.lastIndex)]
    private val cache = object : android.util.LruCache<Int, ImageBitmap>(6) {}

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

class SceneState(val blurred: ImageBitmap?, val origin: Offset, val size: IntSize)
val LocalScene = compositionLocalOf<SceneState?> { null }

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

@Composable
fun SceneHost(on: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val photoIdx = SceneImages.currentPhotoIndex(OrganismSound.scape(context))
    var last by remember { mutableStateOf(photoIdx) }
    if (on) last = photoIdx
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
            Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }.background(Brush.verticalGradient(
                0f to Color(0xA6000000), 0.3f to Color(0x4D000000), 0.6f to Color(0x40000000), 1f to Color(0xBF000000))))
        }
        val state = if (on) SceneState(blurred, origin, size) else null
        val palette = if (on) GlassPu else pu
        val ink = if (on) Color.White else LocalContentColor.current
        val scheme = if (on) SceneScheme else MaterialTheme.colorScheme
        CompositionLocalProvider(LocalScene provides state, LocalPu provides palette, LocalContentColor provides ink) {
            MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) { content() }
        }
    }
}
