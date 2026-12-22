package com.phoneuse.ui.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.phoneuse.R
import kotlin.math.PI
import kotlin.math.cos

/** Real recorded soundscapes (CC0 / public domain, see LICENSES/sounds.md), looped gaplessly by chaining two
 *  MediaPlayers with setNextMediaPlayer. Supports silky cosine-eased fade-in, fade-out, and genuine
 *  overlapping crossfades between tracks. Index 1..12 of OrganismSound.SOUNDS; 0 is the branded WebView sound. */
object AmbientLoops {
    const val DEFAULT_FADE_IN_MS = 800L
    const val DEFAULT_FADE_OUT_MS = 700L
    const val CROSSFADE_IN_MS = 900L
    const val CROSSFADE_OUT_MS = 1050L
    private const val TICK_MS = 16L
    private const val EXPEDITE_MS = 90L
    private const val MAX_FADING_VOICES = 2

    private val RAW_MAP: Map<Int, Int> = mapOf(
        1 to R.raw.ambient_bowl,
        2 to R.raw.ambient_bell,
        3 to R.raw.ambient_rain,
        4 to R.raw.ambient_pink,
        5 to R.raw.ambient_white,
        6 to R.raw.ambient_cafe,
        7 to R.raw.ambient_storm,
        8 to R.raw.ambient_ocean,
        9 to R.raw.ambient_fire,
        10 to R.raw.ambient_forest,
        11 to R.raw.ambient_stream,
        12 to R.raw.ambient_brown,
        18 to R.raw.real_bowls_ensemble,
        25 to R.raw.real_night_crickets,
        26 to R.raw.real_pine_wind,
        27 to R.raw.real_winter_silence,
        28 to R.raw.real_deep_cave,
        29 to R.raw.real_monastery_gong,
        41 to R.raw.real_crystal_bowl,
        42 to R.raw.real_shakuhachi,
        43 to R.raw.real_water_drop,
        44 to R.raw.real_tanpura,
        45 to R.raw.real_arctic_aurora,
        46 to R.raw.real_bamboo_rain,
        47 to R.raw.real_midnight_ocean,
        48 to R.raw.real_alpine_mist,
        49 to R.raw.real_thermal_spring,
        50 to R.raw.real_shishi_odoshi,
        51 to R.raw.real_bamboo_grove,
        52 to R.raw.real_temple_rain,
        53 to R.raw.real_furin_chimes,
        54 to R.raw.real_bowl_small,
        55 to R.raw.real_azure_onsen,
        56 to R.raw.real_zen_night,
        57 to R.raw.real_monastery_morning,
        62 to R.raw.real_bowl_medium,
        63 to R.raw.real_bowl_large,
        64 to R.raw.real_sakura_spring,
        65 to R.raw.real_desert_wind,
        69 to R.raw.real_shamatha_gong,
    )

    fun hasLoop(kind: Int): Boolean = RAW_MAP.containsKey(kind)

    fun playBellCue(c: Context, rawResId: Int = R.raw.ambient_bell, gainScale: Float = 0.72f) {
        val ctx = c.applicationContext
        val vol = (targetVolume * gainScale).coerceIn(0f, 1f)
        runOnMain {
            runCatching {
                val afd = ctx.resources.openRawResourceFd(rawResId) ?: return@runCatching
                val mp = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                    prepare()
                    setVolume(vol, vol)
                    setOnCompletionListener { runCatching { it.release() } }
                    start()
                }
                main.postDelayed({ runCatching { if (mp.isPlaying) mp.stop(); mp.release() } }, 7500L)
            }
        }
    }

    private enum class VoiceState { FADING_IN, PLAYING, FADING_OUT, DRAINING_ZERO, STOPPED }

    private class LoopVoice(
        val kind: Int,
        var current: MediaPlayer?,
        var next: MediaPlayer? = null,
    ) {
        var gain = 0f
        var state = VoiceState.FADING_IN
        var fadeStartMs = SystemClock.uptimeMillis()
        var fadeFromGain = 0f
        var fadeDurationMs = DEFAULT_FADE_IN_MS
        var onFadeOutDone: (() -> Unit)? = null

        fun applyGain(v: Float) {
            gain = v.coerceIn(0f, 1f)
            runCatching { current?.setVolume(gain, gain) }
            runCatching { next?.setVolume(gain, gain) }
        }

        fun releaseAll() {
            state = VoiceState.STOPPED
            current?.let { runCatching { it.setOnCompletionListener(null); it.stop() }; runCatching { it.release() } }
            next?.let { runCatching { it.release() } }
            current = null
            next = null
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private var activeVoice: LoopVoice? = null
    private val fadingVoices = mutableListOf<LoopVoice>()
    private var tickScheduled = false
    @Volatile private var targetVolume = OrganismSound.DEFAULT_VOLUME

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    private fun cosineEase(t: Float): Float {
        val clamped = t.coerceIn(0f, 1f)
        return (0.5 - 0.5 * cos(PI * clamped)).toFloat()
    }

    fun isPlaying(): Boolean = activeVoice != null

    fun setMasterVolume(vol: Float) {
        val v = vol.coerceIn(0f, 1f)
        targetVolume = v
        runOnMain {
            val active = activeVoice
            if (active != null && active.state == VoiceState.PLAYING) {
                active.applyGain(v)
            }
        }
    }

    private fun createPlayer(c: Context, k: Int, initialGain: Float): MediaPlayer? = runCatching {
        val rawId = RAW_MAP[k] ?: return null
        val afd = c.resources.openRawResourceFd(rawId) ?: return null
        MediaPlayer().apply {
            setAudioAttributes(attrs)
            afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            prepare()
            setVolume(initialGain, initialGain)
        }
    }.getOrNull()

    private fun chain(c: Context, voice: LoopVoice, from: MediaPlayer) {
        if (voice.state == VoiceState.STOPPED) return
        val n = createPlayer(c, voice.kind, voice.gain) ?: return
        voice.next = n
        runCatching { from.setNextMediaPlayer(n) }
        from.setOnCompletionListener { done ->
            if (voice.current === done && voice.state != VoiceState.STOPPED) {
                voice.current = n
                voice.next = null
                runCatching { done.release() }
                chain(c, voice, n)
            } else {
                runCatching { done.release() }
            }
        }
    }

    private fun beginFadeOut(voice: LoopVoice, durationMs: Long, onDone: (() -> Unit)? = null) {
        val dur = durationMs.coerceAtLeast(40L)
        voice.state = VoiceState.FADING_OUT
        voice.fadeFromGain = voice.gain
        voice.fadeStartMs = SystemClock.uptimeMillis()
        voice.fadeDurationMs = dur
        if (onDone != null) {
            val prev = voice.onFadeOutDone
            voice.onFadeOutDone = if (prev == null) onDone else { { prev(); onDone() } }
        }
        if (voice !in fadingVoices) fadingVoices.add(voice)
        scheduleTick()
    }

    private fun expediteOverflow() {
        // Never hard-cut a MediaPlayer while gain > 0: smoothly accelerate the oldest fading voices to 90 ms.
        if (fadingVoices.size <= MAX_FADING_VOICES) return
        val excess = fadingVoices.size - MAX_FADING_VOICES
        for (idx in 0 until excess) {
            val v = fadingVoices[idx]
            if (v.state == VoiceState.FADING_OUT && v.fadeDurationMs > EXPEDITE_MS) {
                v.fadeFromGain = v.gain
                v.fadeStartMs = SystemClock.uptimeMillis()
                v.fadeDurationMs = EXPEDITE_MS
            }
        }
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            tickScheduled = false
            val now = SystemClock.uptimeMillis()
            var needsMore = false

            val active = activeVoice
            if (active != null && active.state == VoiceState.FADING_IN) {
                val t = ((now - active.fadeStartMs).toFloat() / active.fadeDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                val eased = cosineEase(t)
                val g = active.fadeFromGain + (targetVolume - active.fadeFromGain) * eased
                active.applyGain(g)
                if (t >= 1f) {
                    active.state = VoiceState.PLAYING
                    active.applyGain(targetVolume)
                } else {
                    needsMore = true
                }
            }

            if (fadingVoices.isNotEmpty()) {
                val iter = fadingVoices.iterator()
                val finishedCallbacks = mutableListOf<() -> Unit>()
                while (iter.hasNext()) {
                    val v = iter.next()
                    if (v.state == VoiceState.DRAINING_ZERO) {
                        v.releaseAll()
                        v.onFadeOutDone?.let { finishedCallbacks.add(it) }
                        v.onFadeOutDone = null
                        iter.remove()
                        continue
                    }
                    val t = ((now - v.fadeStartMs).toFloat() / v.fadeDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    val eased = cosineEase(t)
                    val g = v.fadeFromGain * (1f - eased)
                    if (t >= 1f || g <= 0.0005f) {
                        // Hold exact 0 volume for 1 tick (~16 ms) before stop/release so AudioFlinger never pops.
                        v.applyGain(0f)
                        v.state = VoiceState.DRAINING_ZERO
                        needsMore = true
                    } else {
                        v.applyGain(g)
                        needsMore = true
                    }
                }
                finishedCallbacks.forEach { it.invoke() }
            }

            if (needsMore) scheduleTick()
        }
    }

    private fun scheduleTick() {
        if (!tickScheduled) {
            tickScheduled = true
            main.postDelayed(tickRunnable, TICK_MS)
        }
    }

    fun start(
        c: Context,
        k: Int,
        masterVolume: Float = targetVolume,
        fadeInMs: Long = DEFAULT_FADE_IN_MS,
        crossfadeOutMs: Long = CROSSFADE_OUT_MS,
    ) {
        if (!RAW_MAP.containsKey(k)) return
        val ctx = c.applicationContext
        val vol = masterVolume.coerceIn(0f, 1f)
        targetVolume = vol
        runOnMain {
            val existing = activeVoice
            if (existing != null && existing.kind == k && existing.state != VoiceState.FADING_OUT && existing.state != VoiceState.STOPPED) {
                if (existing.state == VoiceState.PLAYING) existing.applyGain(vol)
                return@runOnMain
            }
            if (existing != null) {
                activeVoice = null
                beginFadeOut(existing, crossfadeOutMs)
            }
            expediteOverflow()

            val p = createPlayer(ctx, k, 0f) ?: return@runOnMain
            val voice = LoopVoice(kind = k, current = p).apply {
                gain = 0f
                state = VoiceState.FADING_IN
                fadeFromGain = 0f
                fadeStartMs = SystemClock.uptimeMillis()
                fadeDurationMs = fadeInMs.coerceAtLeast(80L)
            }
            activeVoice = voice
            runCatching { p.start() }
            chain(ctx, voice, p)
            scheduleTick()
        }
    }

    fun fadeOutAndStop(durationMs: Long = DEFAULT_FADE_OUT_MS, onDone: (() -> Unit)? = null) {
        runOnMain {
            val existing = activeVoice
            activeVoice = null
            if (existing != null) {
                beginFadeOut(existing, durationMs, onDone)
            } else if (fadingVoices.isNotEmpty()) {
                val last = fadingVoices.last()
                if (onDone != null) {
                    val prev = last.onFadeOutDone
                    last.onFadeOutDone = if (prev == null) onDone else { { prev(); onDone() } }
                }
                scheduleTick()
            } else {
                onDone?.invoke()
            }
        }
    }

    fun stop() {
        runOnMain {
            main.removeCallbacks(tickRunnable)
            tickScheduled = false
            activeVoice?.releaseAll()
            activeVoice = null
            fadingVoices.forEach { it.releaseAll() }
            fadingVoices.clear()
        }
    }
}
