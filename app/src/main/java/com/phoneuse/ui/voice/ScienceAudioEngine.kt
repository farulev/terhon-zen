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
 * Supports true stereo binaural beats (Theta 6 Hz, Alpha 10 Hz, Gamma 40 Hz), calibrated 1/f Pink
 * and 1/f^2 Brown noise, harmonic Tibetan Singing Bowl drone, and Box / 4-7-8 Breathing Pacers
 * synced to the central Organism animation via [breathLevel] and [breathPhaseLabel].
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
        BREATH_BOX(20, isBreathPacer = true);

        companion object {
            fun fromScape(index: Int): Mode? = entries.firstOrNull { it.id == index }
        }
    }

    val breathLevel = mutableFloatStateOf(0f)
    val breathPhaseLabel = mutableStateOf("")

    private const val SAMPLE_RATE = 44100
    private const val FRAMES_PER_BUF = 2048

    @Volatile private var running = false
    private var worker: Thread? = null
    private var bellThread: Thread? = null

    fun start(mode: Mode) {
        stop()
        running = true
        worker = Thread({ renderLoop(mode) }, "ScienceAudioEngine-" + mode.name).apply {
            priority = Thread.MAX_PRIORITY
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        worker?.let { t -> runCatching { t.join(250) } }
        worker = null
        breathLevel.floatValue = 0f
        breathPhaseLabel.value = ""
    }

    /** Plays a single warm harmonic Vipassana singing-bowl / temple bell strike (non-blocking). */
    fun playIntervalBell() {
        bellThread?.interrupt()
        bellThread = Thread({
            val durationSec = 4.2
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
                while (frame < totalFrames && !Thread.currentThread().isInterrupted) {
                    val chunk = minOf(FRAMES_PER_BUF, totalFrames - frame)
                    for (i in 0 until chunk) {
                        val t = (frame + i).toDouble() / SAMPLE_RATE
                        val attack = (t / 0.015).coerceAtMost(1.0)
                        var l = 0.0
                        var r = 0.0
                        for (p in partials.indices) {
                            val env = attack * exp(-decays[p] * t) * amps[p]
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
        }, "VipassanaBell").apply {
            isDaemon = true
            start()
        }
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

        var b0L = 0.0; var b1L = 0.0; var b2L = 0.0; var b3L = 0.0; var b4L = 0.0; var b5L = 0.0; var b6L = 0.0
        var b0R = 0.0; var b1R = 0.0; var b2R = 0.0; var b3R = 0.0; var b4R = 0.0; var b5R = 0.0; var b6R = 0.0
        var brownL = 0.0
        var brownR = 0.0

        var sampleIndex = 0L
        val fadeSamples = (SAMPLE_RATE * 1.5).toDouble()

        try {
            track.play()
            while (running) {
                for (i in 0 until FRAMES_PER_BUF) {
                    val t = sampleIndex.toDouble() / SAMPLE_RATE
                    val fade = (sampleIndex.toDouble() / fadeSamples).coerceIn(0.0, 1.0)
                    var left = 0.0
                    var right = 0.0

                    when (mode) {
                        Mode.THETA_6HZ -> {
                            val pad = 0.08 * sin(2.0 * PI * 100.0 * t) * (0.85 + 0.15 * sin(2.0 * PI * 0.08 * t))
                            left = 0.28 * sin(2.0 * PI * 200.0 * t) + pad
                            right = 0.28 * sin(2.0 * PI * 206.0 * t) + pad
                        }
                        Mode.ALPHA_10HZ -> {
                            val pad = 0.07 * sin(2.0 * PI * 110.0 * t) * (0.9 + 0.1 * sin(2.0 * PI * 0.1 * t))
                            left = 0.26 * sin(2.0 * PI * 220.0 * t) + pad
                            right = 0.26 * sin(2.0 * PI * 230.0 * t) + pad
                        }
                        Mode.GAMMA_40HZ -> {
                            val pad = 0.07 * sin(2.0 * PI * 125.0 * t)
                            left = 0.23 * sin(2.0 * PI * 250.0 * t) + pad
                            right = 0.23 * sin(2.0 * PI * 290.0 * t) + pad
                        }
                        Mode.PINK_1F -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            val wR = rng.nextDouble(-1.0, 1.0)
                            b0L = 0.99886 * b0L + wL * 0.0555179
                            b1L = 0.99332 * b1L + wL * 0.0750759
                            b2L = 0.96900 * b2L + wL * 0.1538520
                            b3L = 0.86650 * b3L + wL * 0.3104856
                            b4L = 0.55000 * b4L + wL * 0.5329522
                            b5L = -0.7616 * b5L - wL * 0.0168980
                            val pL = (b0L + b1L + b2L + b3L + b4L + b5L + b6L + wL * 0.5362) * 0.055
                            b6L = wL * 0.115926
                            b0R = 0.99886 * b0R + wR * 0.0555179
                            b1R = 0.99332 * b1R + wR * 0.0750759
                            b2R = 0.96900 * b2R + wR * 0.1538520
                            b3R = 0.86650 * b3R + wR * 0.3104856
                            b4R = 0.55000 * b4R + wR * 0.5329522
                            b5R = -0.7616 * b5R - wR * 0.0168980
                            val pR = (b0R + b1R + b2R + b3R + b4R + b5R + b6R + wR * 0.5362) * 0.055
                            b6R = wR * 0.115926
                            left = pL * 0.85 + pR * 0.15
                            right = pR * 0.85 + pL * 0.15
                        }
                        Mode.BROWN_1F2 -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            val wR = rng.nextDouble(-1.0, 1.0)
                            brownL = (brownL + 0.02 * wL) / 1.02
                            brownR = (brownR + 0.02 * wR) / 1.02
                            val gL = (brownL * 2.6).coerceIn(-0.65, 0.65)
                            val gR = (brownR * 2.6).coerceIn(-0.65, 0.65)
                            left = gL * 0.82 + gR * 0.18
                            right = gR * 0.82 + gL * 0.18
                        }
                        Mode.TIBETAN_DRONE -> {
                            val slow = 0.78 + 0.22 * sin(2.0 * PI * 0.09 * t)
                            val baseL = 0.20 * sin(2.0 * PI * 136.1 * t) +
                                0.11 * sin(2.0 * PI * 272.2 * t + 0.3 * sin(2.0 * PI * 0.25 * t)) +
                                0.06 * sin(2.0 * PI * 408.8 * t)
                            val baseR = 0.20 * sin(2.0 * PI * 136.8 * t) +
                                0.11 * sin(2.0 * PI * 273.0 * t + 0.3 * sin(2.0 * PI * 0.27 * t)) +
                                0.06 * sin(2.0 * PI * 409.5 * t)
                            val cycleT = t % 18.0
                            val chimeEnv = if (cycleT < 5.5) (cycleT / 0.02).coerceAtMost(1.0) * exp(-0.75 * cycleT) else 0.0
                            val chime = chimeEnv * (0.16 * sin(2.0 * PI * 544.4 * t) + 0.09 * sin(2.0 * PI * 816.6 * t))
                            left = baseL * slow + chime
                            right = baseR * slow + chime * 0.95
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
                            left = amp * (0.75 * sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * (freq * 1.5) * t))
                            right = amp * (0.75 * sin(2.0 * PI * (freq + 0.8) * t) + 0.25 * sin(2.0 * PI * (freq * 1.5 + 0.5) * t))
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
                    }

                    buf[i * 2] = ((left * fade).coerceIn(-0.92, 0.92) * 32767.0).toInt().toShort()
                    buf[i * 2 + 1] = ((right * fade).coerceIn(-0.92, 0.92) * 32767.0).toInt().toShort()
                    sampleIndex++
                }
                if (!running) break
                track.write(buf, 0, buf.size)
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}