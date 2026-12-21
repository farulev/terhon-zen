package com.phoneuse.ui.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time stereo 44.1 kHz DSP synthesizer for science-backed meditation & focus soundscapes.
 */
object ScienceAudioEngine {
    enum class Mode(
        val id: Int,
        val binaural: Boolean = false,
        val isBreathPacer: Boolean = false,
    ) {
        THETA_6HZ(13, binaural = true),
        ALPHA_10HZ(14, binaural = true),
        GAMMA_40HZ(15, binaural = true),
        PINK_1F(16),
        BROWN_1F2(17),
        TIBETAN_DRONE(18),
        BREATH_478(19, isBreathPacer = true),
        BREATH_BOX(20, isBreathPacer = true),
        DELTA_2HZ(21, binaural = true),
        DRONE_432HZ(22),
        SOLFEGGIO_528HZ(23),
        OM_136HZ(24),
        NIGHT_CRICKETS(25),
        PINE_WIND(26),
        WINTER_SILENCE(27),
        DEEP_CAVE(28),
        MONASTERY_GONG(29),
        ANAPANA_BREATH(30, isBreathPacer = true),
        SCHUMANN_783HZ(31, binaural = true),
        ISOCHRONIC_THETA_55HZ(32),
        GROUNDING_174HZ(33),
        RELEASE_396HZ(34);

        companion object {
            fun fromScape(index: Int): Mode? = entries.firstOrNull { it.id == index }
        }
    }

    val breathLevel = mutableFloatStateOf(0f)
    val breathPhaseLabel = mutableStateOf("")

    private const val SAMPLE_RATE = 44100
    private const val FRAMES_PER_BUF = 2048

    @Volatile private var running = false
    @Volatile private var targetVolume = OrganismSound.DEFAULT_VOLUME
    @Volatile private var fadingOut = false
    private var worker: Thread? = null
    private var bellThread: Thread? = null

    fun setMasterVolume(vol: Float) {
        targetVolume = vol.coerceIn(0f, 1f)
    }

    fun start(mode: Mode, masterVolume: Float = targetVolume) {
        stop()
        targetVolume = masterVolume.coerceIn(0f, 1f)
        fadingOut = false
        running = true
        worker = Thread({ renderLoop(mode) }, "ScienceAudioEngine-" + mode.name).apply {
            priority = Thread.MAX_PRIORITY
            isDaemon = true
            start()
        }
    }

    fun fadeOutAndStop(onDone: (() -> Unit)? = null) {
        if (!running) {
            onDone?.invoke()
            return
        }
        fadingOut = true
        Thread({
            runCatching { Thread.sleep(1900) }
            stop()
            onDone?.invoke()
        }, "ScienceAudioEngine-FadeOut").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        fadingOut = false
        worker?.let { t -> runCatching { t.join(250) } }
        worker = null
        breathLevel.floatValue = 0f
        breathPhaseLabel.value = ""
    }

    /** Plays a single warm harmonic Vipassana singing-bowl / temple bell strike (non-blocking). */
    fun playIntervalBell(volumeScale: Float = targetVolume.coerceIn(0.30f, 1f)) {
        bellThread?.interrupt()
        bellThread = Thread({
            val durationSec = 4.5
            val totalFrames = (SAMPLE_RATE * durationSec).toInt()
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(FRAMES_PER_BUF * 4)
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@Thread

            try {
                track.play()
                val buf = ShortArray(FRAMES_PER_BUF * 2)
                var frame = 0
                val partials = doubleArrayOf(216.0, 588.0, 1084.0, 1692.0)
                val amps = doubleArrayOf(0.45, 0.25, 0.14, 0.08)
                val decays = doubleArrayOf(0.85, 1.35, 2.0, 2.9)
                val gain = volumeScale.coerceIn(0.25f, 1f).toDouble()
                while (frame < totalFrames && !Thread.currentThread().isInterrupted) {
                    val chunk = minOf(FRAMES_PER_BUF, totalFrames - frame)
                    for (i in 0 until chunk) {
                        val t = (frame + i).toDouble() / SAMPLE_RATE
                        val attack = (t / 0.018).coerceAtMost(1.0)
                        var l = 0.0
                        var r = 0.0
                        for (p in partials.indices) {
                            val env = attack * exp(-decays[p] * t) * amps[p] * gain
                            val w = 2.0 * PI * partials[p] * t
                            val beat = 1.0 + 0.08 * sin(2.0 * PI * (1.2 + p * 0.4) * t)
                            l += env * beat * sin(w)
                            r += env * beat * sin(w + 0.18 * p)
                        }
                        buf[i * 2] = (l.coerceIn(-0.95, 0.95) * 32767.0).toInt().toShort()
                        buf[i * 2 + 1] = (r.coerceIn(-0.95, 0.95) * 32767.0).toInt().toShort()
                    }
                    track.write(buf, 0, chunk * 2)
                    frame += chunk
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }, "VipassanaBell").apply { isDaemon = true; start() }
    }

    private fun renderLoop(mode: Mode) {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(FRAMES_PER_BUF * 4)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        val buf = ShortArray(FRAMES_PER_BUF * 2)
        val rng = Random(System.nanoTime())
        var sampleIndex = 0L

        var pb0L = 0.0; var pb1L = 0.0; var pb2L = 0.0; var pb3L = 0.0; var pb4L = 0.0; var pb5L = 0.0; var pb6L = 0.0
        var pb0R = 0.0; var pb1R = 0.0; var pb2R = 0.0; var pb3R = 0.0; var pb4R = 0.0; var pb5R = 0.0; var pb6R = 0.0
        var brownL = 0.0; var brownR = 0.0

        var smoothVol = targetVolume.toDouble()
        var fadeOutEnv = 1.0
        val fadeInSamples = SAMPLE_RATE * 1.5
        val fadeOutStep = 1.0 / (SAMPLE_RATE * 1.8)

        try {
            track.play()
            while (running) {
                val desiredVol = targetVolume.toDouble()
                val isFadingOut = fadingOut
                for (i in 0 until FRAMES_PER_BUF) {
                    val t = sampleIndex.toDouble() / SAMPLE_RATE
                    val fadeIn = (sampleIndex.toDouble() / fadeInSamples).coerceIn(0.0, 1.0)
                    smoothVol += (desiredVol - smoothVol) * 0.0005
                    if (isFadingOut) {
                        fadeOutEnv = (fadeOutEnv - fadeOutStep).coerceAtLeast(0.0)
                    }
                    val masterGain = fadeIn * fadeOutEnv * smoothVol

                    var left = 0.0
                    var right = 0.0

                    when (mode) {
                        Mode.DELTA_2HZ -> {
                            val bed = 0.06 * sin(2.0 * PI * 68.05 * t) * (0.85 + 0.15 * sin(2.0 * PI * 0.06 * t))
                            left = 0.30 * sin(2.0 * PI * 136.1 * t) + bed
                            right = 0.30 * sin(2.0 * PI * 138.1 * t) + bed
                        }
                        Mode.THETA_6HZ -> {
                            val bed = 0.06 * sin(2.0 * PI * 87.0 * t) * (0.85 + 0.15 * sin(2.0 * PI * 0.07 * t))
                            left = 0.30 * sin(2.0 * PI * 174.0 * t) + bed
                            right = 0.30 * sin(2.0 * PI * 180.0 * t) + bed
                        }
                        Mode.ALPHA_10HZ -> {
                            val bed = 0.05 * sin(2.0 * PI * 108.0 * t) * (0.88 + 0.12 * sin(2.0 * PI * 0.08 * t))
                            left = 0.28 * sin(2.0 * PI * 216.0 * t) + bed
                            right = 0.28 * sin(2.0 * PI * 226.0 * t) + bed
                        }
                        Mode.GAMMA_40HZ -> {
                            val bed = 0.05 * sin(2.0 * PI * 128.0 * t)
                            left = 0.24 * sin(2.0 * PI * 256.0 * t) + bed
                            right = 0.24 * sin(2.0 * PI * 296.0 * t) + bed
                        }
                        Mode.DRONE_432HZ -> {
                            val breath = 0.86 + 0.14 * sin(2.0 * PI * 0.055 * t)
                            val shimmerL = 0.88 + 0.12 * sin(2.0 * PI * 0.19 * t)
                            val shimmerR = 0.88 + 0.12 * sin(2.0 * PI * 0.23 * t + 0.7)
                            val base = 0.18 * sin(2.0 * PI * 108.0 * t) + 0.16 * sin(2.0 * PI * 216.0 * t)
                            left = breath * (base + 0.12 * shimmerL * sin(2.0 * PI * 432.0 * t) + 0.04 * sin(2.0 * PI * 648.0 * t))
                            right = breath * (base + 0.12 * shimmerR * sin(2.0 * PI * 432.4 * t) + 0.04 * sin(2.0 * PI * 648.3 * t))
                        }
                        Mode.SOLFEGGIO_528HZ -> {
                            val swell = 0.85 + 0.15 * sin(2.0 * PI * 0.06 * t)
                            val pad = 0.15 * sin(2.0 * PI * 132.0 * t) + 0.15 * sin(2.0 * PI * 264.0 * t)
                            val bellCycle = t % 14.0
                            val chime = (bellCycle / 0.04).coerceAtMost(1.0) * exp(-0.42 * bellCycle) * 0.12
                            left = swell * (pad + 0.11 * sin(2.0 * PI * 528.0 * t)) + chime * sin(2.0 * PI * 528.0 * t)
                            right = swell * (pad + 0.11 * sin(2.0 * PI * 528.5 * t)) + chime * sin(2.0 * PI * 528.3 * t + 0.3)
                        }
                        Mode.OM_136HZ -> {
                            val cycle = 0.84 + 0.16 * sin(2.0 * PI * 0.045 * t)
                            val pluck = (t % 6.0).let { p -> (p / 0.12).coerceAtMost(1.0) * exp(-0.45 * p) }
                            val f0 = 136.1
                            val droneL = 0.22 * sin(2.0 * PI * f0 * t) +
                                0.11 * sin(2.0 * PI * (f0 * 1.5) * t) +
                                0.09 * sin(2.0 * PI * (f0 * 2.0) * t) +
                                0.05 * pluck * sin(2.0 * PI * (f0 * 3.0) * t)
                            val droneR = 0.22 * sin(2.0 * PI * (f0 + 0.25) * t) +
                                0.11 * sin(2.0 * PI * (f0 * 1.5 - 0.2) * t) +
                                0.09 * sin(2.0 * PI * (f0 * 2.0 + 0.3) * t) +
                                0.05 * pluck * sin(2.0 * PI * (f0 * 3.0 + 0.4) * t)
                            left = cycle * droneL
                            right = cycle * droneR
                        }
                        Mode.PINK_1F -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            pb0L = 0.99886 * pb0L + wL * 0.0555179
                            pb1L = 0.99332 * pb1L + wL * 0.0750759
                            pb2L = 0.96900 * pb2L + wL * 0.1538520
                            pb3L = 0.86650 * pb3L + wL * 0.3104856
                            pb4L = 0.55000 * pb4L + wL * 0.5329522
                            pb5L = -0.7616 * pb5L - wL * 0.0168980
                            val pL = (pb0L + pb1L + pb2L + pb3L + pb4L + pb5L + pb6L + wL * 0.5362) * 0.055
                            pb6L = wL * 0.115926

                            val wR = rng.nextDouble(-1.0, 1.0)
                            pb0R = 0.99886 * pb0R + wR * 0.0555179
                            pb1R = 0.99332 * pb1R + wR * 0.0750759
                            pb2R = 0.96900 * pb2R + wR * 0.1538520
                            pb3R = 0.86650 * pb3R + wR * 0.3104856
                            pb4R = 0.55000 * pb4R + wR * 0.5329522
                            pb5R = -0.7616 * pb5R - wR * 0.0168980
                            val pR = (pb0R + pb1R + pb2R + pb3R + pb4R + pb5R + pb6R + wR * 0.5362) * 0.055
                            pb6R = wR * 0.115926

                            left = pL
                            right = pR
                        }
                        Mode.BROWN_1F2 -> {
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.025) * 0.996
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.025) * 0.996
                            left = brownL.coerceIn(-0.85, 0.85) * 0.55
                            right = brownR.coerceIn(-0.85, 0.85) * 0.55
                        }
                        Mode.TIBETAN_DRONE -> {
                            val swell = 0.82 + 0.18 * sin(2.0 * PI * 0.07 * t)
                            val droneL = swell * (0.16 * sin(2.0 * PI * 136.1 * t) + 0.08 * sin(2.0 * PI * 272.2 * t) + 0.04 * sin(2.0 * PI * 408.3 * t))
                            val droneR = swell * (0.16 * sin(2.0 * PI * 136.6 * t) + 0.08 * sin(2.0 * PI * 272.6 * t) + 0.04 * sin(2.0 * PI * 408.8 * t))
                            val b = t % 18.0
                            val strikeEnv = (b / 0.025).coerceAtMost(1.0) * exp(-0.34 * b)
                            val beating = 1.0 + 0.12 * sin(2.0 * PI * 1.45 * b)
                            val bowlL = strikeEnv * beating * (0.20 * sin(2.0 * PI * 216.0 * b) + 0.11 * sin(2.0 * PI * 588.0 * b) + 0.06 * sin(2.0 * PI * 1084.0 * b))
                            val bowlR = strikeEnv * beating * (0.20 * sin(2.0 * PI * 216.4 * b + 0.2) + 0.11 * sin(2.0 * PI * 588.6 * b + 0.4) + 0.06 * sin(2.0 * PI * 1084.8 * b))
                            left = droneL + bowlL
                            right = droneR + bowlR
                        }
                        Mode.BREATH_478 -> {
                            val c = t % 19.0
                            val level = when {
                                c < 4.0 -> 0.5 - 0.5 * cos(PI * c / 4.0)
                                c < 11.0 -> 1.0
                                else -> 0.5 + 0.5 * cos(PI * (c - 11.0) / 8.0)
                            }
                            if (i == 0) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = when {
                                    c < 4.0 -> if (ru) "Вдох · 4 с" else "Inhale · 4s"
                                    c < 11.0 -> if (ru) "Задержка · 7 с" else "Hold · 7s"
                                    else -> if (ru) "Выдох · 8 с" else "Exhale · 8s"
                                }
                            }
                            val freq = 148.0 + 44.0 * level
                            val amp = 0.10 + 0.20 * level
                            left = amp * (0.72 * sin(2.0 * PI * freq * t) + 0.28 * sin(2.0 * PI * (freq * 1.5) * t))
                            right = amp * (0.72 * sin(2.0 * PI * (freq + 0.6) * t) + 0.28 * sin(2.0 * PI * (freq * 1.5 + 0.4) * t))
                        }
                        Mode.BREATH_BOX -> {
                            val c = t % 16.0
                            val level = when {
                                c < 4.0 -> 0.5 - 0.5 * cos(PI * c / 4.0)
                                c < 8.0 -> 1.0
                                c < 12.0 -> 0.5 + 0.5 * cos(PI * (c - 8.0) / 4.0)
                                else -> 0.0
                            }
                            if (i == 0) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = when {
                                    c < 4.0 -> if (ru) "Вдох · 4 с" else "Inhale · 4s"
                                    c < 8.0 -> if (ru) "Пауза · 4 с" else "Hold · 4s"
                                    c < 12.0 -> if (ru) "Выдох · 4 с" else "Exhale · 4s"
                                    else -> if (ru) "Пауза · 4 с" else "Rest · 4s"
                                }
                            }
                            val freq = 160.0 + 38.0 * level
                            val amp = 0.10 + 0.19 * level
                            left = amp * (0.75 * sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * (freq * 1.5) * t))
                            right = amp * (0.75 * sin(2.0 * PI * (freq + 0.7) * t) + 0.25 * sin(2.0 * PI * (freq * 1.5 + 0.4) * t))
                        }
                        Mode.NIGHT_CRICKETS -> {
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.015) * 0.996
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.015) * 0.996
                            val c1 = ((t % 1.35) < 0.42).let { on -> if (on) 0.5 - 0.5 * cos(2.0 * PI * 14.0 * (t % 1.35)) else 0.0 }
                            val c2 = (((t + 0.55) % 1.72) < 0.48).let { on -> if (on) 0.5 - 0.5 * cos(2.0 * PI * 12.5 * ((t + 0.55) % 1.72)) else 0.0 }
                            val chirpL = 0.055 * c1 * sin(2.0 * PI * 4250.0 * t) + 0.030 * c2 * sin(2.0 * PI * 4620.0 * t)
                            val chirpR = 0.030 * c1 * sin(2.0 * PI * 4250.0 * t + 0.6) + 0.055 * c2 * sin(2.0 * PI * 4620.0 * t + 0.2)
                            left = brownL * 0.22 + chirpL
                            right = brownR * 0.22 + chirpR
                        }
                        Mode.PINE_WIND -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            val wR = rng.nextDouble(-1.0, 1.0)
                            pb0L = 0.992 * pb0L + wL * 0.045
                            pb1L = 0.965 * pb1L + pb0L * 0.08
                            pb0R = 0.992 * pb0R + wR * 0.045
                            pb1R = 0.965 * pb1R + pb0R * 0.08
                            val gustL = 0.45 + 0.55 * (0.5 + 0.5 * sin(2.0 * PI * 0.075 * t)) * (0.7 + 0.3 * sin(2.0 * PI * 0.031 * t + 1.1))
                            val gustR = 0.45 + 0.55 * (0.5 + 0.5 * sin(2.0 * PI * 0.068 * t + 0.9)) * (0.7 + 0.3 * sin(2.0 * PI * 0.027 * t + 2.3))
                            left = (pb1L * 0.85).coerceIn(-0.8, 0.8) * gustL
                            right = (pb1R * 0.85).coerceIn(-0.8, 0.8) * gustR
                        }
                        Mode.WINTER_SILENCE -> {
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.012) * 0.9975
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.012) * 0.9975
                            val hush = 0.78 + 0.22 * sin(2.0 * PI * 0.04 * t)
                            left = brownL.coerceIn(-0.6, 0.6) * 0.28 * hush
                            right = brownR.coerceIn(-0.6, 0.6) * 0.28 * hush
                        }
                        Mode.DEEP_CAVE -> {
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.018) * 0.997
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.018) * 0.997
                            val chamber = 0.09 * sin(2.0 * PI * 64.0 * t) + 0.05 * sin(2.0 * PI * 96.0 * t) * (0.8 + 0.2 * sin(2.0 * PI * 0.05 * t))
                            val d = t % 7.4
                            val dropEnv = if (d < 0.35) exp(-14.0 * d) else 0.0
                            val dropFreq = 920.0 + 380.0 * (d / 0.35).coerceAtMost(1.0)
                            val drop = 0.14 * dropEnv * sin(2.0 * PI * dropFreq * d)
                            left = brownL * 0.28 + chamber + drop * 0.85
                            right = brownR * 0.28 + chamber + drop * 0.55
                        }
                        Mode.MONASTERY_GONG -> {
                            val g = t % 22.0
                            val env = (g / 0.045).coerceAtMost(1.0) * exp(-0.19 * g)
                            val shimmer = 1.0 + 0.14 * sin(2.0 * PI * 0.85 * g)
                            val gongL = env * shimmer * (
                                0.26 * sin(2.0 * PI * 98.0 * g) +
                                0.14 * sin(2.0 * PI * 196.4 * g) +
                                0.09 * sin(2.0 * PI * 287.0 * g) +
                                0.05 * sin(2.0 * PI * 412.5 * g)
                            )
                            val gongR = env * shimmer * (
                                0.26 * sin(2.0 * PI * 98.3 * g + 0.2) +
                                0.14 * sin(2.0 * PI * 196.0 * g + 0.5) +
                                0.09 * sin(2.0 * PI * 287.7 * g + 0.3) +
                                0.05 * sin(2.0 * PI * 412.0 * g + 0.7)
                            )
                            val bed = 0.05 * sin(2.0 * PI * 98.0 * t) * (0.85 + 0.15 * sin(2.0 * PI * 0.04 * t))
                            left = gongL + bed
                            right = gongR + bed
                        }
                        Mode.ANAPANA_BREATH -> {
                            val c = t % 10.0
                            val level = if (c < 5.0) 0.5 - 0.5 * cos(PI * c / 5.0) else 0.5 + 0.5 * cos(PI * (c - 5.0) / 5.0)
                            if (i == 0) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = if (c < 5.0) (if (ru) "Вдох · Анапана" else "Inhale · Anapana") else (if (ru) "Выдох · Анапана" else "Exhale · Anapana")
                            }
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.022) * 0.992
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.022) * 0.992
                            val airAmp = 0.12 + 0.38 * level
                            val tone = (0.04 + 0.06 * level) * sin(2.0 * PI * (136.1 + 18.0 * level) * t)
                            left = brownL * airAmp + tone
                            right = brownR * airAmp + tone
                        }
                        Mode.SCHUMANN_783HZ -> {
                            val bed = 0.07 * sin(2.0 * PI * 72.0 * t) * (0.85 + 0.15 * sin(2.0 * PI * 0.05 * t))
                            left = 0.28 * sin(2.0 * PI * 144.0 * t) + bed
                            right = 0.28 * sin(2.0 * PI * 151.83 * t) + bed
                        }
                        Mode.ISOCHRONIC_THETA_55HZ -> {
                            val pulse = 0.32 + 0.68 * (0.5 + 0.5 * sin(2.0 * PI * 5.5 * t))
                            val padL = 0.20 * sin(2.0 * PI * 174.0 * t) + 0.10 * sin(2.0 * PI * 261.0 * t)
                            val padR = 0.20 * sin(2.0 * PI * 174.3 * t) + 0.10 * sin(2.0 * PI * 261.4 * t)
                            left = pulse * padL
                            right = pulse * padR
                        }
                        Mode.GROUNDING_174HZ -> {
                            val breath = 0.85 + 0.15 * sin(2.0 * PI * 0.05 * t)
                            val sub = 0.16 * sin(2.0 * PI * 87.0 * t)
                            left = breath * (sub + 0.18 * sin(2.0 * PI * 174.0 * t) + 0.06 * sin(2.0 * PI * 348.0 * t))
                            right = breath * (sub + 0.18 * sin(2.0 * PI * 174.35 * t) + 0.06 * sin(2.0 * PI * 348.5 * t))
                        }
                        Mode.RELEASE_396HZ -> {
                            val breath = 0.85 + 0.15 * sin(2.0 * PI * 0.055 * t)
                            val base = 0.16 * sin(2.0 * PI * 198.0 * t)
                            left = breath * (base + 0.15 * sin(2.0 * PI * 396.0 * t) + 0.05 * sin(2.0 * PI * 594.0 * t))
                            right = breath * (base + 0.15 * sin(2.0 * PI * 396.4 * t) + 0.05 * sin(2.0 * PI * 594.5 * t))
                        }
                    }

                    buf[i * 2] = ((left * masterGain).coerceIn(-0.92, 0.92) * 32767.0).toInt().toShort()
                    buf[i * 2 + 1] = ((right * masterGain).coerceIn(-0.92, 0.92) * 32767.0).toInt().toShort()
                    sampleIndex++
                }
                if (!running) break
                track.write(buf, 0, buf.size)
                if (isFadingOut && fadeOutEnv <= 0.0001) break
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}
