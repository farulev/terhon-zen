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

/**
 * Strict 1-to-1 photo-to-sound mapping (25 sounds + 1 dedicated Silent/No Sound scene = 26 unique photos).
 * Zero duplicates, zero random mismatches: every sound always shows its own curated matching scene.
 */
object SceneImages {
    val SILENT_PHOTO = R.drawable.scene_zen_tea

    /** Exact 1-to-1 order matching OrganismSound.SOUNDS (indices 0..24). */
    val SOUND_PHOTOS = intArrayOf(
        R.drawable.scene_organism,      // 0: Organism (bioluminescent golden filaments in obsidian midnight water)
        R.drawable.scene_bowl,          // 1: Singing bowl (mirror alpine lake)
        R.drawable.scene_bell,          // 2: Temple bell (Himalayan monastery under Milky Way)
        R.drawable.scene_rain,          // 3: Rain (raindrops on glass)
        R.drawable.scene_pink,          // 4: Pink noise (minimalist sand dunes)
        R.drawable.scene_white,         // 5: White noise (misty pine fog)
        R.drawable.scene_cafe,          // 6: Café (warm sunlit café window)
        R.drawable.scene_storm,         // 7: Thunderstorm (dramatic lightning sky)
        R.drawable.scene_ocean,         // 8: Ocean waves (deep blue curling wave)
        R.drawable.scene_fire,          // 9: Fireplace (warm hearth flames)
        R.drawable.scene_forest,        // 10: Forest birds (sunbeams through morning forest)
        R.drawable.scene_stream,        // 11: Stream (mountain brook)
        R.drawable.scene_brown,         // 12: Brown noise (warm golden starry night)
        R.drawable.scene_sunset_sea,    // 13: Theta 6 Hz (twilight pagoda mirror lake)
        R.drawable.scene_sand_zen,      // 14: Alpha 10 Hz (Kyoto Ryōan-ji Zen rock garden)
        R.drawable.scene_cosmos,        // 15: Gamma 40 Hz (deep space luminous nebula)
        R.drawable.scene_pine_fog,      // 16: Pink Noise 1/f (minimalist misty canal)
        R.drawable.scene_waterfall,     // 17: Brown Noise 1/f² (emerald forest waterfall)
        R.drawable.scene_tibetan_bowl,  // 18: Tibetan Singing Bowls (golden meditating Buddha)
        R.drawable.scene_pagoda,        // 19: 4-7-8 Breathing (golden dawn sailboat horizon)
        R.drawable.scene_glacier,       // 20: Box Breathing (crisp alpine snow peak)
        R.drawable.scene_moon,          // 21: Delta 2 Hz (deep Milky Way over dark night lake)
        R.drawable.scene_desert_dusk,   // 22: 432 Hz Harmonic (golden sunset water reflection)
        R.drawable.scene_blossom,       // 23: 528 Hz Solfeggio (delicate cherry blossoms)
        R.drawable.scene_sacred_om,     // 24: Sacred Om 136.1 Hz (ESO Carina Nebula deep space)
        R.drawable.scene_v8_crickets,   // 25: Night crickets (fireflies in night trees)
        R.drawable.scene_v8_pine_wind,  // 26: Pine wind (moody dark pine canopy)
        R.drawable.scene_v8_winter,     // 27: Winter silence (twilight foggy winter silhouette)
        R.drawable.scene_v8_cave,       // 28: Deep cave (dark basalt sea cave)
        R.drawable.scene_v8_gong,       // 29: Monastery gong (incense smoke on deep shadow)
        R.drawable.scene_v8_anapana,    // 30: Anapana breath (serene twilight misty lake)
        R.drawable.scene_v8_schumann,   // 31: Schumann 7.83 Hz (ISS Earth airglow horizon)
        R.drawable.scene_v8_isochronic, // 32: Isochronic Theta 5.5 Hz (NASA Hubble Sombrero Galaxy)
        R.drawable.scene_v8_174hz,      // 33: 174 Hz Grounding (dark volcanic basalt earth)
        R.drawable.scene_v8_396hz,      // 34: 396 Hz Release (NASA Hubble Orion Nebula)
        R.drawable.scene_pro_smr_14hz,       // 35: SMR 14 Hz (NASA Hubble M51 Whirlpool Galaxy)
        R.drawable.scene_pro_deep_theta,     // 36: Deep Theta 4.5 Hz (NASA Hubble Helix Nebula)
        R.drawable.scene_pro_epsilon,        // 37: Epsilon 0.5 Hz (NASA JWST First Deep Field)
        R.drawable.scene_pro_gamma_pink,     // 38: 40 Hz + Pink Mask (NASA Hubble Crab Nebula)
        R.drawable.scene_pro_285hz,          // 39: 285 Hz Restoration (NASA Hubble Lagoon Nebula)
        R.drawable.scene_pro_852hz,          // 40: 852 Hz Clarity (Deep Starfield & Pleiades)
        R.drawable.scene_pro_crystal_bowl,   // 41: Crystal Bowl (Luminous Glacial Blue Ice Cave)
        R.drawable.scene_pro_shakuhachi,     // 42: Shakuhachi Breath (Arashiyama Bamboo Grove)
        R.drawable.scene_pro_zen_drop,       // 43: Zen Water Drop (Dark Water Ripples)
        R.drawable.scene_pro_tanpura,        // 44: Deep Tanpura (Glowing Diya Oil Lamp)
        R.drawable.scene_pro_aurora,         // 45: Arctic Aurora (Abisko Aurora Borealis)
        R.drawable.scene_pro_bamboo_rain,    // 46: Bamboo Rain (Macro Raindrops on Dark Leaf)
        R.drawable.scene_pro_midnight_ocean, // 47: Midnight Ocean (Nocturnal Moonlit Surf)
        R.drawable.scene_pro_alpine_mist,    // 48: Alpine Mist (Misty Blue Mountains Fog)
        R.drawable.scene_pro_thermal_spring, // 49: Thermal Spring (Steaming Golden Dawn Hot Spring)
        R.drawable.scene_v14_shishi_odoshi,  // 50: Shishi-odoshi (Japanese Bamboo Water Fountain)
        R.drawable.scene_v14_bamboo_grove,   // 51: Kyoto Bamboo Grove (Arashiyama Sunlit Bamboo)
        R.drawable.scene_v14_temple_rain,    // 52: Temple Roof Rain (Kyoto Nanzen-ji Maple & Eaves)
        R.drawable.scene_v14_furin_chimes,   // 53: Fūrin Wind Chimes (Japanese Glass Wind Chimes)
        R.drawable.scene_v14_singing_bowl,   // 54: Tibetan Singing Bowl (Golden Engraved Singing Bowl)
        R.drawable.scene_v14_azure_onsen,    // 55: Azure Onsen Spring (Biei Turquoise Mineral Pond)
        R.drawable.scene_v14_zen_night,      // 56: Zen Garden Night (Kiyomizu-dera Illuminated Night)
        R.drawable.scene_v14_monastery_dawn, // 57: Monastery Morning (Paro Taktsang Himalayan Dawn)
        R.drawable.scene_v14_vipassana_scan, // 58: Vipassana Body Scan (Golden Buddhist Temple)
        R.drawable.scene_v14_metta_lotus,    // 59: Metta Bhavana (Sacred Pink Lotus on Pond)
        R.drawable.scene_v14_zen_counting,   // 60: Zen Breath Counting 1–10 (Ryōan-ji Zen Sand Garden)
        R.drawable.scene_v14_coherent_breath,// 61: Coherent Breathing 5.5s (EHT Black Hole on pure black space)
        R.drawable.scene_v15_bowl_medium,    // 62: Medium Tibetan Singing Bowl
        R.drawable.scene_v15_bowl_large,     // 63: Large Tibetan Singing Bowl
        R.drawable.scene_v15_sakura,         // 64: Sakura Blossom
        R.drawable.scene_v15_desert_wind,    // 65: Desert Wind
        R.drawable.scene_v15_vipassana_bell, // 66: Vipassana Interval Bell (5 min)
        R.drawable.scene_v15_nadi_shodhana,  // 67: Nadi Shodhana
        R.drawable.scene_v15_phys_sigh,      // 68: Physiological Sigh
        R.drawable.scene_v15_shamatha_gong,  // 69: Shamatha Gong (Itsukushima Torii Sunrise)
        R.drawable.scene_v15_walking_med,    // 70: Walking Meditation (Chankrama)
        R.drawable.scene_v15_gamma_40_pulse, // 71: Gamma 40 Hz Pulse (NASA MESSENGER Mercury)
        R.drawable.scene_v15_alpha_10_iso,   // 72: Alpha 10 Hz Isochronic (NASA Clementine Moon)
        R.drawable.scene_v17_guqin,          // 73: Chinese Guqin (Real Pexels #38808554)
        R.drawable.scene_v17_guzheng,        // 74: Chinese Guzheng (Real Pexels #29253120)
        R.drawable.scene_v17_mokugyo,        // 75: Buddhist Mokugyo & Chant (Real Pexels #35045945)
        R.drawable.scene_v17_shinrin_yoku,   // 76: Japanese Cedar Forest (Real Pexels #16714962)
        R.drawable.scene_v17_om_chanting,    // 77: Sacred Om Chanting (Real Pexels #32925068)
        R.drawable.scene_v17_heart_sutra,    // 78: Heart Sutra Tibetan (Real Pexels #6650411)
        R.drawable.scene_v17_monastic_om,    // 79: Deep Monastic Om (Real Pexels #5910505)
        R.drawable.scene_v17_koto,           // 80: Classic Japanese Koto
        R.drawable.scene_v17_bamboo_flute,   // 81: Pure Solo Bamboo Flute
        R.drawable.scene_v17_erhu,           // 82: Chinese Erhu & Nature
        R.drawable.scene_v17_om_mani,        // 83: Om Mani Padme Hum
        R.drawable.scene_v17_sakura_sakura,  // 84: Sakura, Sakura (Real Pexels #36855580)
        R.drawable.scene_v17_zen_tea,        // 85: Zen Tea Strings
        R.drawable.scene_v17_frogs_pond,     // 86: Evening Frog Pond (Real Pexels #28607791)
        R.drawable.scene_v17_cicadas,        // 87: Midsummer Cicadas (Real Pexels #38599049)
        R.drawable.scene_v17_tsukubai,       // 88: Tsukubai Stone Basin (Real Pexels #15534597)
        R.drawable.scene_v17_bonsho,         // 89: Temple Bonsho Bell (Real Pexels #39374829)
        R.drawable.scene_v17_suikinkutsu,    // 90: Japanese Suikinkutsu (Real Pexels #22941028)
        R.drawable.scene_v17_sakura_bees,    // 91: Spring Blossom Honeybees (Real Pexels #6136527)
        R.drawable.scene_v17_bamboo_grove,   // 92: Japanese Bamboo Grove (Real Pexels #31158816)
        R.drawable.scene_v17_kyoto_bell,     // 93: Kyoto Meditation Bell (Real Pexels #16469213)
        R.drawable.scene_v17_twilight_owls,  // 94: Mountain Twilight Owls (Real Pexels #31418358)
    )

    fun resFor(scapeIndex: Int, silent: Boolean): Int =
        if (silent) SILENT_PHOTO else SOUND_PHOTOS[scapeIndex.coerceIn(0, SOUND_PHOTOS.lastIndex)]

    private val cache = object : android.util.LruCache<Int, ImageBitmap>(6) {}

    fun blurred(c: Context, drawableRes: Int): ImageBitmap? {
        cache.get(drawableRes)?.let { return it }
        val opts = BitmapFactory.Options().apply { inSampleSize = 8; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val src = runCatching { BitmapFactory.decodeResource(c.resources, drawableRes, opts) }.getOrNull() ?: return null
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        repeat(3) { boxBlur(px, w, h, 6) }
        val out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
        cache.put(drawableRes, out); return out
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
    val silent = OrganismSound.silentMode(context)
    val scapeIdx = OrganismSound.scape(context)
    val targetRes = SceneImages.resFor(scapeIdx, silent)
    var lastRes by remember { mutableStateOf(targetRes) }
    if (on) lastRes = targetRes
    var origin by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val blurred by produceState<ImageBitmap?>(null, lastRes, on) {
        if (on) value = withContext(Dispatchers.Default) { SceneImages.blurred(context.applicationContext, lastRes) }
    }
    val alpha by animateFloatAsState(if (on) 1f else 0f, tween(650), label = "scene")
    Box(modifier.onGloballyPositioned { origin = it.positionInRoot(); size = it.size }) {
        if (alpha > 0.001f) {
            Crossfade(targetState = lastRes, animationSpec = tween(850), modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }, label = "sceneFade") { resId ->
                Image(painterResource(resId), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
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
