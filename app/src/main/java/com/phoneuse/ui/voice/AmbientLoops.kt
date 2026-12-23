package com.phoneuse.ui.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.phoneuse.R
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Real recorded soundscapes (CC0 / public domain, see LICENSES/sounds.md), looped seamlessly with a
 *  dual-player A/B equal-power crossfade (cos / sin, cos^2 + sin^2 = 1) so there is never an Android
 *  MediaPlayer loop-boundary click, dip, or abrupt restart. Supports silky cosine-eased fade-in,
 *  fade-out, dynamic volume updates, pause/resume, and overlapping crossfades between tracks. */
object AmbientLoops {
    const val DEFAULT_FADE_IN_MS = 800L
    const val DEFAULT_FADE_OUT_MS = 700L
    const val CROSSFADE_IN_MS = 900L
    const val CROSSFADE_OUT_MS = 1050L
    const val LOOP_CROSSFADE_MAX_MS = 3500L
    private const val LOOP_MIN_DURATION_FOR_XFADE_MS = 400L
    private const val TICK_MS = 25L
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
        73 to R.raw.real_v17_guqin,
        74 to R.raw.real_v17_guzheng,
        75 to R.raw.real_v17_mokugyo,
        76 to R.raw.real_v17_shinrin_yoku,
        77 to R.raw.real_v17_om_chanting,
        78 to R.raw.real_v17_heart_sutra,
        79 to R.raw.real_v17_monastic_om,
        80 to R.raw.real_v17_koto,
        81 to R.raw.real_v17_bamboo_flute,
        82 to R.raw.real_v17_erhu,
        83 to R.raw.real_v17_om_mani,
        84 to R.raw.real_v17_sakura_sakura,
        85 to R.raw.real_v17_zen_tea,
        86 to R.raw.real_v17_frogs_pond,
        87 to R.raw.real_v17_cicadas,
        88 to R.raw.real_v17_tsukubai,
        89 to R.raw.real_v17_bonsho,
        90 to R.raw.real_v17_suikinkutsu,
        91 to R.raw.real_v17_sakura_bees,
        92 to R.raw.real_v17_bamboo_grove,
        93 to R.raw.real_v17_kyoto_bell,
        94 to R.raw.real_v17_twilight_owls,
    )

    fun hasLoop(kind: Int): Boolean = RAW_MAP.containsKey(kind)

    /** Safe equal-power loop crossfade window: min(3500 ms, duration / 4), or 0 for very short/invalid durations. */
    fun computeLoopCrossfadeMs(durationMs: Long): Long {
        if (durationMs <= LOOP_MIN_DURATION_FOR_XFADE_MS) return 0L
        return minOf(LOOP_CROSSFADE_MAX_MS, durationMs / 4L)
    }

    /** Equal-power crossfade gains (outGain, inGain) where outGain^2 + inGain^2 == 1.0 across [0, 1]. */
    fun equalPowerGains(progress: Float): Pair<Float, Float> {
        val p = progress.coerceIn(0f, 1f).toDouble()
        val angle = p * (PI / 2.0)
        return cos(angle).toFloat() to sin(angle).toFloat()
    }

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
        val ctx: Context,
        val kind: Int,
        var current: MediaPlayer?,
        var currentDurationMs: Long,
    ) {
        var next: MediaPlayer? = null
        var nextDurationMs: Long = 0L
        var nextPreparing: Boolean = false

        var loopXfadeActive: Boolean = false
        var loopXfadeStartMs: Long = 0L
        var loopXfadeDurationMs: Long = 0L

        var paused: Boolean = false
        var pausedAtMs: Long = 0L

        var gain: Float = 0f
        var state: VoiceState = VoiceState.FADING_IN
        var fadeStartMs: Long = SystemClock.uptimeMillis()
        var fadeFromGain: Float = 0f
        var fadeDurationMs: Long = DEFAULT_FADE_IN_MS
        var onFadeOutDone: (() -> Unit)? = null

        fun currentLoopProgress(now: Long): Float {
            if (!loopXfadeActive) return 0f
            val elapsed = (now - loopXfadeStartMs).coerceAtLeast(0L)
            return (elapsed.toFloat() / loopXfadeDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        }

        fun applyVolumes(now: Long = SystemClock.uptimeMillis()) {
            val g = gain.coerceIn(0f, 1f)
            if (loopXfadeActive) {
                val (outG, inG) = equalPowerGains(currentLoopProgress(now))
                val curVol = (g * outG).coerceIn(0f, 1f)
                val nxtVol = (g * inG).coerceIn(0f, 1f)
                runCatching { current?.setVolume(curVol, curVol) }
                runCatching { next?.setVolume(nxtVol, nxtVol) }
            } else {
                runCatching { current?.setVolume(g, g) }
                runCatching { next?.setVolume(0f, 0f) }
            }
        }

        fun setVoiceGain(v: Float, now: Long = SystemClock.uptimeMillis()) {
            gain = v.coerceIn(0f, 1f)
            applyVolumes(now)
        }

        fun releaseAll() {
            state = VoiceState.STOPPED
            loopXfadeActive = false
            nextPreparing = false
            paused = false
            safeRelease(current)
            safeRelease(next)
            current = null
            next = null
            currentDurationMs = 0L
            nextDurationMs = 0L
        }
    }

    private val main: Handler by lazy { Handler(Looper.getMainLooper()) }
    private val prepExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "AmbientLoopPrep").apply { isDaemon = true }
    }
    private var activeVoice: LoopVoice? = null
    private val fadingVoices = mutableListOf<LoopVoice>()
    private var tickScheduled = false
    @Volatile private var targetVolume = OrganismSound.DEFAULT_VOLUME

    private val attrs: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    private fun safeRelease(mp: MediaPlayer?) {
        if (mp == null) return
        runCatching { mp.setOnCompletionListener(null) }
        runCatching { mp.setVolume(0f, 0f) }
        runCatching { if (mp.isPlaying) mp.stop() }
        runCatching { mp.release() }
    }

    private fun cosineEase(t: Float): Float {
        val clamped = t.coerceIn(0f, 1f)
        return (0.5 - 0.5 * cos(PI * clamped)).toFloat()
    }

    fun isPlaying(): Boolean {
        val v = activeVoice ?: return false
        return !v.paused && v.state != VoiceState.STOPPED
    }

    fun setMasterVolume(vol: Float) {
        val v = vol.coerceIn(0f, 1f)
        targetVolume = v
        runOnMain {
            val active = activeVoice
            if (active != null && active.state == VoiceState.PLAYING) {
                active.setVoiceGain(v)
            }
        }
    }

    fun setVolume(vol: Float) = setMasterVolume(vol)

    private fun createPlayer(c: Context, k: Int, initialGain: Float): MediaPlayer? = runCatching {
        val rawId = RAW_MAP[k] ?: return null
        val afd = c.resources.openRawResourceFd(rawId) ?: return null
        MediaPlayer().apply {
            setAudioAttributes(attrs)
            afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            isLooping = false
            prepare()
            setVolume(initialGain, initialGain)
        }
    }.getOrNull()

    private fun attachCompletionGuard(voice: LoopVoice, mp: MediaPlayer) {
        mp.setOnCompletionListener { done ->
            runOnMain {
                if (voice.state == VoiceState.STOPPED) {
                    safeRelease(done)
                    return@runOnMain
                }
                if (voice.current === done) {
                    val nxt = voice.next
                    if (nxt != null) {
                        val wasCrossfading = voice.loopXfadeActive
                        voice.loopXfadeActive = false
                        voice.current = nxt
                        voice.currentDurationMs = voice.nextDurationMs
                        voice.next = null
                        voice.nextDurationMs = 0L
                        attachCompletionGuard(voice, nxt)
                        if (!wasCrossfading && !voice.paused) {
                            runCatching { nxt.start() }
                        }
                        voice.applyVolumes()
                        safeRelease(done)
                        schedulePrepareNext(voice)
                    } else {
                        safeRelease(done)
                        voice.current = null
                        voice.currentDurationMs = 0L
                        voice.loopXfadeActive = false
                        if (!voice.paused && voice.state != VoiceState.FADING_OUT && voice.state != VoiceState.DRAINING_ZERO) {
                            schedulePrepareNext(voice)
                        }
                    }
                } else {
                    safeRelease(done)
                }
            }
        }
    }

    /** Asynchronously prepares the next MediaPlayer B off the main thread so starting B at the
     *  crossfade point has zero I/O latency and zero audio glitch. */
    private fun schedulePrepareNext(voice: LoopVoice) {
        if (voice.state == VoiceState.STOPPED || voice.state == VoiceState.DRAINING_ZERO) return
        if (voice.next != null || voice.nextPreparing) return
        voice.nextPreparing = true
        val ctx = voice.ctx
        val kind = voice.kind
        prepExecutor.execute {
            val prepared = createPlayer(ctx, kind, 0f)
            val dur = prepared?.let { runCatching { it.duration.toLong() }.getOrDefault(0L) } ?: 0L
            main.post {
                voice.nextPreparing = false
                if (prepared == null) return@post
                if (voice.state == VoiceState.STOPPED || voice.state == VoiceState.DRAINING_ZERO) {
                    safeRelease(prepared)
                    return@post
                }
                if (voice.current == null) {
                    // Recovery path if current completed before next was ready
                    voice.current = prepared
                    voice.currentDurationMs = dur
                    attachCompletionGuard(voice, prepared)
                    voice.applyVolumes()
                    if (!voice.paused) runCatching { prepared.start() }
                    schedulePrepareNext(voice)
                } else if (voice.next == null) {
                    voice.next = prepared
                    voice.nextDurationMs = dur
                } else {
                    safeRelease(prepared)
                }
            }
        }
    }

    private fun updateVoiceLoopCrossfade(voice: LoopVoice, now: Long) {
        if (voice.paused || voice.state == VoiceState.STOPPED || voice.state == VoiceState.DRAINING_ZERO) return
        val cur = voice.current ?: return

        if (!voice.loopXfadeActive) {
            var dur = voice.currentDurationMs
            if (dur <= 0L) {
                dur = runCatching { cur.duration.toLong() }.getOrDefault(0L)
                voice.currentDurationMs = dur
            }
            val xfadeMs = computeLoopCrossfadeMs(dur)
            if (dur <= 0L || xfadeMs <= 0L) return

            if (voice.next == null && !voice.nextPreparing) {
                schedulePrepareNext(voice)
            }

            val isPlaying = runCatching { cur.isPlaying }.getOrDefault(false)
            if (!isPlaying) return
            val pos = runCatching { cur.currentPosition.toLong() }.getOrDefault(-1L)
            if (pos >= 0L && pos >= dur - xfadeMs) {
                val nxt = voice.next
                if (nxt != null) {
                    val remaining = (dur - pos).coerceIn(250L, xfadeMs)
                    runCatching { nxt.setVolume(0f, 0f) }
                    val started = runCatching { nxt.start(); true }.getOrDefault(false)
                    if (started) {
                        voice.loopXfadeActive = true
                        voice.loopXfadeStartMs = now
                        voice.loopXfadeDurationMs = remaining
                        voice.applyVolumes(now)
                    }
                } else if (!voice.nextPreparing) {
                    schedulePrepareNext(voice)
                }
            }
        } else {
            val progress = voice.currentLoopProgress(now)
            voice.applyVolumes(now)
            if (progress >= 1f) {
                val old = voice.current
                val nxt = voice.next
                voice.loopXfadeActive = false
                if (nxt != null) {
                    voice.current = nxt
                    voice.currentDurationMs = voice.nextDurationMs
                    voice.next = null
                    voice.nextDurationMs = 0L
                    attachCompletionGuard(voice, nxt)
                    voice.applyVolumes(now)
                    safeRelease(old)
                    schedulePrepareNext(voice)
                }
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
            if (active != null && !active.paused && active.state != VoiceState.STOPPED) {
                if (active.state == VoiceState.FADING_IN) {
                    val t = ((now - active.fadeStartMs).toFloat() / active.fadeDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    val eased = cosineEase(t)
                    val g = active.fadeFromGain + (targetVolume - active.fadeFromGain) * eased
                    active.setVoiceGain(g, now)
                    if (t >= 1f) {
                        active.state = VoiceState.PLAYING
                        active.setVoiceGain(targetVolume, now)
                    }
                }
                updateVoiceLoopCrossfade(active, now)
                needsMore = true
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
                        // Hold exact 0 volume for 1 tick (~25 ms) before stop/release so AudioFlinger never pops.
                        v.setVoiceGain(0f, now)
                        v.state = VoiceState.DRAINING_ZERO
                        needsMore = true
                    } else {
                        v.setVoiceGain(g, now)
                        updateVoiceLoopCrossfade(v, now)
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
                if (existing.paused) resume()
                if (existing.state == VoiceState.PLAYING) existing.setVoiceGain(vol)
                return@runOnMain
            }
            if (existing != null) {
                activeVoice = null
                beginFadeOut(existing, crossfadeOutMs)
            }
            expediteOverflow()

            val p = createPlayer(ctx, k, 0f) ?: return@runOnMain
            val dur = runCatching { p.duration.toLong() }.getOrDefault(0L)
            val voice = LoopVoice(ctx = ctx, kind = k, current = p, currentDurationMs = dur).apply {
                gain = 0f
                state = VoiceState.FADING_IN
                fadeFromGain = 0f
                fadeStartMs = SystemClock.uptimeMillis()
                fadeDurationMs = fadeInMs.coerceAtLeast(300L)
            }
            activeVoice = voice
            attachCompletionGuard(voice, p)
            runCatching { p.start() }
            schedulePrepareNext(voice)
            scheduleTick()
        }
    }

    fun pause() {
        runOnMain {
            val v = activeVoice ?: return@runOnMain
            if (v.paused || v.state == VoiceState.STOPPED) return@runOnMain
            v.paused = true
            v.pausedAtMs = SystemClock.uptimeMillis()
            runCatching { if (v.current?.isPlaying == true) v.current?.pause() }
            if (v.loopXfadeActive) {
                runCatching { if (v.next?.isPlaying == true) v.next?.pause() }
            }
        }
    }

    fun resume() {
        runOnMain {
            val v = activeVoice ?: return@runOnMain
            if (!v.paused || v.state == VoiceState.STOPPED) return@runOnMain
            val now = SystemClock.uptimeMillis()
            val pausedDelta = (now - v.pausedAtMs).coerceAtLeast(0L)
            if (v.loopXfadeActive) {
                v.loopXfadeStartMs += pausedDelta
            }
            if (v.state == VoiceState.FADING_IN) {
                v.fadeStartMs += pausedDelta
            }
            v.paused = false
            v.applyVolumes(now)
            runCatching { v.current?.start() }
            if (v.loopXfadeActive) {
                runCatching { v.next?.start() }
            }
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
