package com.phoneuse.ui.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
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
        ORGANISM(0),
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
        RELEASE_396HZ(34),
        PRO_SMR_14HZ(35, binaural = true),
        PRO_DEEP_THETA_4_5HZ(36, binaural = true),
        PRO_EPSILON_0_5HZ(37, binaural = true),
        PRO_GAMMA_PINK(38, binaural = true),
        PRO_285HZ(39),
        PRO_852HZ(40),
        PRO_CRYSTAL_BOWL(41),
        PRO_SHAKUHACHI(42),
        PRO_ZEN_DROP(43),
        PRO_TANPURA(44),
        PRO_AURORA_WIND(45),
        PRO_BAMBOO_RAIN(46),
        PRO_MIDNIGHT_OCEAN(47),
        PRO_ALPINE_MIST(48),
        PRO_THERMAL_SPRING(49);

        companion object {
            fun fromScape(index: Int): Mode? = entries.firstOrNull { it.id == index }
        }
    }

    val breathLevel = mutableFloatStateOf(0f)
    val breathPhaseLabel = mutableStateOf("")

    const val DEFAULT_FADE_IN_MS = 800L
    const val DEFAULT_FADE_OUT_MS = 700L
    const val CROSSFADE_IN_MS = 900L
    const val CROSSFADE_OUT_MS = 1050L
    private const val EXPEDITE_MS = 70L
    private const val MAX_FADING_VOICES = 2

    private const val SAMPLE_RATE = 44100
    private const val FRAMES_PER_BUF = 2048

    private class DspVoice(
        val mode: Mode,
        fadeInMs: Long,
    ) {
        @Volatile var fadingOut = false
        @Volatile var fadeOutDurationMs = DEFAULT_FADE_OUT_MS
        @Volatile var onFadeDone: (() -> Unit)? = null
        var done = false

        private val rng = Random(System.nanoTime())
        private var sampleIndex = 0L
        private val fadeInSamples = (SAMPLE_RATE * (fadeInMs / 1000.0)).coerceAtLeast(1.0)
        private var fadeOutStarted = false
        private var fadeOutStartEnv = 1.0
        private var fadeOutProgress = 0.0

        private var pb0L = 0.0; private var pb1L = 0.0; private var pb2L = 0.0; private var pb3L = 0.0
        private var pb4L = 0.0; private var pb5L = 0.0; private var pb6L = 0.0
        private var pb0R = 0.0; private var pb1R = 0.0; private var pb2R = 0.0; private var pb3R = 0.0
        private var pb4R = 0.0; private var pb5R = 0.0; private var pb6R = 0.0
        private var brownL = 0.0; private var brownR = 0.0

        fun mixInto(mixL: DoubleArray, mixR: DoubleArray, isActiveVoice: Boolean) {
            val isFadingOut = fadingOut
            val fadeOutStep = 1.0 / (SAMPLE_RATE * (fadeOutDurationMs / 1000.0)).coerceAtLeast(1.0)
            for (i in 0 until FRAMES_PER_BUF) {
                val t = sampleIndex.toDouble() / SAMPLE_RATE
                val inProgress = (sampleIndex.toDouble() / fadeInSamples).coerceIn(0.0, 1.0)
                val fadeIn = 0.5 - 0.5 * cos(PI * inProgress)
                val env: Double
                if (isFadingOut) {
                    if (!fadeOutStarted) {
                        fadeOutStarted = true
                        fadeOutStartEnv = fadeIn
                    }
                    fadeOutProgress = (fadeOutProgress + fadeOutStep).coerceAtMost(1.0)
                    env = fadeOutStartEnv * (0.5 + 0.5 * cos(PI * fadeOutProgress))
                    if (fadeOutProgress >= 1.0) {
                        done = true
                        sampleIndex++
                        continue
                    }
                } else {
                    env = fadeIn
                }

                var left = 0.0
                var right = 0.0
                    when (mode) {
                        Mode.ORGANISM -> {
                            // Native 3-lobe cello-tuned living organism (C2 / G2 / D3 + warm fifth & octave shimmer).
                            val breath1 = 0.72 + 0.28 * sin(2.0 * PI * 0.11 * t)
                            val breath2 = 0.74 + 0.26 * sin(2.0 * PI * 0.13 * t + 1.4)
                            val breath3 = 0.72 + 0.28 * sin(2.0 * PI * 0.17 * t + 2.8)
                            // Gentle organic sub-pulse (~33 bpm, completely click-free).
                            val pulse = 0.88 + 0.12 * (0.5 - 0.5 * cos(2.0 * PI * 0.55 * t))
                            // Lobe 1: C2 (65.41 Hz) + C3 (130.81 Hz) warm cello fundamental
                            val lobeC = breath1 * (
                                0.20 * sin(2.0 * PI * 65.41 * t) +
                                0.11 * sin(2.0 * PI * 130.81 * t + 0.2) +
                                0.04 * sin(2.0 * PI * 196.23 * t)
                            )
                            // Lobe 2: G2 (98.00 Hz) + G3 (196.00 Hz) resonant center
                            val lobeG = breath2 * (
                                0.18 * sin(2.0 * PI * 98.00 * t + 0.5) +
                                0.10 * sin(2.0 * PI * 196.18 * t) +
                                0.035 * sin(2.0 * PI * 294.00 * t)
                            )
                            // Lobe 3: D3 (146.83 Hz) + D4 (293.66 Hz) airy upper voice
                            val lobeD = breath3 * (
                                0.15 * sin(2.0 * PI * 146.83 * t + 1.1) +
                                0.08 * sin(2.0 * PI * 293.84 * t) +
                                0.03 * sin(2.0 * PI * 440.49 * t)
                            )
                            // Delicate high harmonic shimmer (A4 / G4) drifting slowly in stereo
                            val shimmerEnv = 0.5 + 0.5 * sin(2.0 * PI * 0.045 * t)
                            val shimmerL = 0.028 * shimmerEnv * sin(2.0 * PI * 392.00 * t)
                            val shimmerR = 0.028 * (1.0 - 0.4 * shimmerEnv) * sin(2.0 * PI * 440.00 * t + 0.9)
                            left = pulse * (lobeC * 0.85 + lobeG * 0.65 + lobeD * 0.35) + shimmerL
                            right = pulse * (lobeC * 0.35 + lobeG * 0.65 + lobeD * 0.85) + shimmerR
                        }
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
                            if (i == 0 && isActiveVoice) {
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
                            if (i == 0 && isActiveVoice) {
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
                            if (i == 0 && isActiveVoice) {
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
                        Mode.PRO_SMR_14HZ -> {
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.015) * 0.996
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.015) * 0.996
                            val bed = 0.05 * sin(2.0 * PI * 110.0 * t)
                            left = 0.26 * sin(2.0 * PI * 220.0 * t) + bed + brownL * 0.14
                            right = 0.26 * sin(2.0 * PI * 234.0 * t) + bed + brownR * 0.14
                        }
                        Mode.PRO_DEEP_THETA_4_5HZ -> {
                            val shimmer = 0.86 + 0.14 * sin(2.0 * PI * 0.045 * t)
                            val sub = 0.06 * sin(2.0 * PI * 80.0 * t)
                            left = shimmer * (0.28 * sin(2.0 * PI * 160.0 * t) + 0.04 * sin(2.0 * PI * 320.0 * t)) + sub
                            right = shimmer * (0.28 * sin(2.0 * PI * 164.5 * t) + 0.04 * sin(2.0 * PI * 329.0 * t)) + sub
                        }
                        Mode.PRO_EPSILON_0_5HZ -> {
                            val warmth = 0.88 + 0.12 * sin(2.0 * PI * 0.03 * t)
                            val sub = 0.09 * sin(2.0 * PI * 60.0 * t)
                            left = warmth * (0.27 * sin(2.0 * PI * 120.0 * t) + sub)
                            right = warmth * (0.27 * sin(2.0 * PI * 120.5 * t) + sub)
                        }
                        Mode.PRO_GAMMA_PINK -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            pb0L = 0.99886 * pb0L + wL * 0.0555179
                            pb1L = 0.99332 * pb1L + wL * 0.0750759
                            pb2L = 0.96900 * pb2L + wL * 0.1538520
                            val pL = (pb0L + pb1L + pb2L + wL * 0.25) * 0.042
                            val wR = rng.nextDouble(-1.0, 1.0)
                            pb0R = 0.99886 * pb0R + wR * 0.0555179
                            pb1R = 0.99332 * pb1R + wR * 0.0750759
                            pb2R = 0.96900 * pb2R + wR * 0.1538520
                            val pR = (pb0R + pb1R + pb2R + wR * 0.25) * 0.042
                            left = 0.20 * sin(2.0 * PI * 200.0 * t) + pL
                            right = 0.20 * sin(2.0 * PI * 240.0 * t) + pR
                        }
                        Mode.PRO_285HZ -> {
                            val breath = 0.84 + 0.16 * sin(2.0 * PI * 0.05 * t)
                            val sub = 0.14 * sin(2.0 * PI * 142.5 * t)
                            left = breath * (sub + 0.18 * sin(2.0 * PI * 285.0 * t) + 0.07 * sin(2.0 * PI * 427.5 * t))
                            right = breath * (sub + 0.18 * sin(2.0 * PI * 285.3 * t) + 0.07 * sin(2.0 * PI * 427.9 * t))
                        }
                        Mode.PRO_852HZ -> {
                            val swell = 0.85 + 0.15 * sin(2.0 * PI * 0.045 * t)
                            val padL = 0.16 * sin(2.0 * PI * 213.0 * t) + 0.12 * sin(2.0 * PI * 426.0 * t) + 0.065 * sin(2.0 * PI * 852.0 * t)
                            val padR = 0.16 * sin(2.0 * PI * 213.25 * t) + 0.12 * sin(2.0 * PI * 426.4 * t) + 0.065 * sin(2.0 * PI * 852.5 * t)
                            left = swell * padL
                            right = swell * padR
                        }
                        Mode.PRO_CRYSTAL_BOWL -> {
                            val c = t % 16.0
                            val strike = (c / 0.06).coerceAtMost(1.0) * exp(-0.26 * c)
                            val shimmer = 1.0 + 0.10 * sin(2.0 * PI * 1.15 * c)
                            val bed = 0.07 * sin(2.0 * PI * 256.0 * t) * (0.85 + 0.15 * sin(2.0 * PI * 0.06 * t))
                            left = bed + strike * shimmer * (0.18 * sin(2.0 * PI * 512.0 * c) + 0.07 * sin(2.0 * PI * 1024.0 * c) + 0.03 * sin(2.0 * PI * 1418.0 * c))
                            right = bed + strike * shimmer * (0.18 * sin(2.0 * PI * 512.6 * c + 0.3) + 0.07 * sin(2.0 * PI * 1024.8 * c) + 0.03 * sin(2.0 * PI * 1419.2 * c))
                        }
                        Mode.PRO_SHAKUHACHI -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            val wR = rng.nextDouble(-1.0, 1.0)
                            pb0L = 0.985 * pb0L + wL * 0.06
                            pb0R = 0.985 * pb0R + wR * 0.06
                            val phrase = 0.5 - 0.5 * cos(2.0 * PI * 0.065 * t)
                            val vib = 1.0 + 0.004 * sin(2.0 * PI * 4.2 * t)
                            val f = (if (((t / 15.38).toInt() % 3) == 0) 293.66 else if (((t / 15.38).toInt() % 3) == 1) 261.63 else 220.0) * vib
                            val tone = phrase * (0.14 * sin(2.0 * PI * f * t) + 0.05 * sin(2.0 * PI * (f * 2.0) * t))
                            val breathAir = (0.04 + 0.10 * phrase)
                            left = tone + pb0L * breathAir
                            right = tone * 0.96 + pb0R * breathAir
                        }
                        Mode.PRO_ZEN_DROP -> {
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.012) * 0.997
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.012) * 0.997
                            val d1 = t % 4.7
                            val e1 = if (d1 < 0.45) exp(-11.0 * d1) else 0.0
                            val f1 = 780.0 + 460.0 * (d1 / 0.45).coerceAtMost(1.0)
                            val drop1 = 0.18 * e1 * sin(2.0 * PI * f1 * d1)
                            val d2 = (t + 2.1) % 6.3
                            val e2 = if (d2 < 0.40) exp(-12.5 * d2) else 0.0
                            val f2 = 1040.0 + 380.0 * (d2 / 0.40).coerceAtMost(1.0)
                            val drop2 = 0.13 * e2 * sin(2.0 * PI * f2 * d2)
                            val echo = 0.04 * sin(2.0 * PI * 72.0 * t)
                            left = brownL * 0.20 + echo + drop1 * 0.9 + drop2 * 0.45
                            right = brownR * 0.20 + echo + drop1 * 0.45 + drop2 * 0.9
                        }
                        Mode.PRO_TANPURA -> {
                            val sa = 130.81
                            val pa = sa * 1.5
                            val step = t % 8.0
                            fun pluck(offset: Double, freq: Double): Double {
                                val dt = (step - offset + 8.0) % 8.0
                                val env = (dt / 0.08).coerceAtMost(1.0) * exp(-0.48 * dt)
                                return env * (0.14 * sin(2.0 * PI * freq * dt) + 0.08 * sin(2.0 * PI * freq * 2.0 * dt) + 0.05 * sin(2.0 * PI * freq * 3.0 * dt) + 0.03 * sin(2.0 * PI * freq * 4.0 * dt))
                            }
                            val sL = pluck(0.0, pa) + pluck(2.0, sa * 2.0) + pluck(4.0, sa * 2.0) + pluck(6.0, sa)
                            val sR = pluck(0.03, pa + 0.2) + pluck(2.02, sa * 2.0 + 0.25) + pluck(4.02, sa * 2.0 - 0.2) + pluck(6.03, sa + 0.15)
                            left = sL
                            right = sR
                        }
                        Mode.PRO_AURORA_WIND -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            val wR = rng.nextDouble(-1.0, 1.0)
                            pb0L = 0.995 * pb0L + wL * 0.032
                            pb0R = 0.995 * pb0R + wR * 0.032
                            val swell = 0.55 + 0.45 * sin(2.0 * PI * 0.04 * t)
                            val iceL = 0.035 * swell * sin(2.0 * PI * 528.0 * t) + 0.025 * sin(2.0 * PI * 792.0 * t)
                            val iceR = 0.035 * swell * sin(2.0 * PI * 528.7 * t) + 0.025 * sin(2.0 * PI * 792.9 * t)
                            left = pb0L * 0.60 * swell + iceL
                            right = pb0R * 0.60 * swell + iceR
                        }
                        Mode.PRO_BAMBOO_RAIN -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            val wR = rng.nextDouble(-1.0, 1.0)
                            pb0L = 0.94 * pb0L + wL * 0.18
                            pb0R = 0.94 * pb0R + wR * 0.18
                            val dropL = if (rng.nextDouble() < 0.0018) rng.nextDouble(-0.45, 0.45) else 0.0
                            val dropR = if (rng.nextDouble() < 0.0018) rng.nextDouble(-0.45, 0.45) else 0.0
                            left = (pb0L * 0.34 + dropL * 0.45).coerceIn(-0.85, 0.85)
                            right = (pb0R * 0.34 + dropR * 0.45).coerceIn(-0.85, 0.85)
                        }
                        Mode.PRO_MIDNIGHT_OCEAN -> {
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.026) * 0.997
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.026) * 0.997
                            val swellL = 0.25 + 0.75 * (0.5 - 0.5 * cos(2.0 * PI * 0.075 * t))
                            val swellR = 0.25 + 0.75 * (0.5 - 0.5 * cos(2.0 * PI * 0.075 * t + 0.55))
                            val deep = 0.06 * sin(2.0 * PI * 54.0 * t) * swellL
                            left = brownL.coerceIn(-0.85, 0.85) * 0.62 * swellL + deep
                            right = brownR.coerceIn(-0.85, 0.85) * 0.62 * swellR + deep
                        }
                        Mode.PRO_ALPINE_MIST -> {
                            val wL = rng.nextDouble(-1.0, 1.0)
                            val wR = rng.nextDouble(-1.0, 1.0)
                            pb0L = 0.996 * pb0L + wL * 0.028
                            pb1L = 0.980 * pb1L + pb0L * 0.05
                            pb0R = 0.996 * pb0R + wR * 0.028
                            pb1R = 0.980 * pb1R + pb0R * 0.05
                            val drift = 0.60 + 0.40 * sin(2.0 * PI * 0.035 * t)
                            left = pb1L * 0.75 * drift
                            right = pb1R * 0.75 * (0.60 + 0.40 * sin(2.0 * PI * 0.035 * t + 1.2))
                        }
                        Mode.PRO_THERMAL_SPRING -> {
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.022) * 0.994
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.022) * 0.994
                            val bubbleL = 0.04 * sin(2.0 * PI * 180.0 * t) * (0.5 + 0.5 * sin(2.0 * PI * 1.9 * t))
                            val bubbleR = 0.04 * sin(2.0 * PI * 195.0 * t) * (0.5 + 0.5 * sin(2.0 * PI * 2.3 * t + 0.8))
                            left = brownL.coerceIn(-0.8, 0.8) * 0.44 + bubbleL
                            right = brownR.coerceIn(-0.8, 0.8) * 0.44 + bubbleR
                        }
                    }

                mixL[i] += left * env
                mixR[i] += right * env
                sampleIndex++
            }
        }
    }

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var activeVoice: DspVoice? = null
    private val voices = mutableListOf<DspVoice>()
    @Volatile private var mixerRunning = false
    private var mixerThread: Thread? = null
    @Volatile private var targetVolume = OrganismSound.DEFAULT_VOLUME
    private var bellThread: Thread? = null

    fun isPlaying(): Boolean = activeVoice != null

    fun setMasterVolume(vol: Float) {
        targetVolume = vol.coerceIn(0f, 1f)
    }

    private fun ensureMixerRunningLocked() {
        if (!mixerRunning || mixerThread == null || mixerThread?.isAlive != true) {
            mixerRunning = true
            mixerThread = Thread({ mixerLoop() }, "ScienceAudioEngine-Mixer").apply {
                priority = Thread.MAX_PRIORITY
                isDaemon = true
                start()
            }
        }
    }

    fun start(
        mode: Mode,
        masterVolume: Float = targetVolume,
        fadeInMs: Long = DEFAULT_FADE_IN_MS,
        crossfadeOutMs: Long = CROSSFADE_OUT_MS,
    ) {
        targetVolume = masterVolume.coerceIn(0f, 1f)
        synchronized(lock) {
            val current = activeVoice
            if (current != null && current.mode == mode && !current.fadingOut && !current.done) {
                ensureMixerRunningLocked()
                return
            }
            if (current != null) {
                current.fadeOutDurationMs = crossfadeOutMs.coerceAtLeast(80L)
                current.fadingOut = true
                activeVoice = null
            }
            // Cap simultaneous fading voices without ever hard-cutting: smoothly expedite the oldest.
            val fading = voices.filter { it.fadingOut && !it.done }
            if (fading.size > MAX_FADING_VOICES) {
                val excess = fading.size - MAX_FADING_VOICES
                for (idx in 0 until excess) {
                    fading[idx].fadeOutDurationMs = EXPEDITE_MS
                }
            }
            if (!mode.isBreathPacer) {
                breathLevel.floatValue = 0f
                breathPhaseLabel.value = ""
            }
            val next = DspVoice(mode = mode, fadeInMs = fadeInMs.coerceAtLeast(80L))
            activeVoice = next
            voices.add(next)
            ensureMixerRunningLocked()
        }
    }

    fun fadeOutAndStop(durationMs: Long = DEFAULT_FADE_OUT_MS, onDone: (() -> Unit)? = null) {
        val dur = durationMs.coerceAtLeast(80L)
        var attached = false
        synchronized(lock) {
            val current = activeVoice
            activeVoice = null
            if (current != null) {
                current.fadeOutDurationMs = dur
                if (onDone != null) {
                    val prev = current.onFadeDone
                    current.onFadeDone = if (prev == null) onDone else { { prev(); onDone() } }
                }
                current.fadingOut = true
                attached = true
            } else if (voices.isNotEmpty()) {
                val last = voices.last()
                if (last.fadeOutDurationMs > dur) last.fadeOutDurationMs = dur
                if (onDone != null) {
                    val prev = last.onFadeDone
                    last.onFadeDone = if (prev == null) onDone else { { prev(); onDone() } }
                }
                attached = true
            }
            breathLevel.floatValue = 0f
            breathPhaseLabel.value = ""
        }
        if (!attached && onDone != null) {
            mainHandler.post { onDone() }
        }
    }

    fun stop() {
        val threadToJoin: Thread?
        synchronized(lock) {
            activeVoice = null
            voices.forEach { it.onFadeDone = null }
            voices.clear()
            mixerRunning = false
            threadToJoin = mixerThread
            mixerThread = null
        }
        threadToJoin?.let { runCatching { it.join(250) } }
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

    /** Single persistent AudioTrack internal DSP mixer: zero AudioTrack open/close pops on track switches. */
    private fun mixerLoop() {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(FRAMES_PER_BUF * 4)
        val bufBytes = maxOf(minBuf * 3, FRAMES_PER_BUF * 4 * 4)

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
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: run {
            synchronized(lock) { mixerRunning = false; mixerThread = null }
            return
        }

        val mixL = DoubleArray(FRAMES_PER_BUF)
        val mixR = DoubleArray(FRAMES_PER_BUF)
        val buf = ShortArray(FRAMES_PER_BUF * 2)
        val silenceBuf = ShortArray(FRAMES_PER_BUF * 2)
        var smoothVol = targetVolume.toDouble()

        try {
            track.play()
            while (mixerRunning) {
                val snapshot: List<DspVoice>
                val currentActive: DspVoice?
                synchronized(lock) {
                    snapshot = if (voices.isEmpty()) emptyList() else ArrayList(voices)
                    currentActive = activeVoice
                }
                if (snapshot.isEmpty()) {
                    // Write ~46 ms silence tail so the hardware audio HAL drains cleanly with zero teardown pop.
                    track.write(silenceBuf, 0, silenceBuf.size)
                    synchronized(lock) {
                        if (voices.isEmpty()) {
                            mixerRunning = false
                            mixerThread = null
                            break
                        }
                    }
                    continue
                }

                mixL.fill(0.0)
                mixR.fill(0.0)
                for (v in snapshot) {
                    v.mixInto(mixL, mixR, isActiveVoice = (v === currentActive))
                }

                val desiredVol = targetVolume.toDouble()
                for (i in 0 until FRAMES_PER_BUF) {
                    smoothVol += (desiredVol - smoothVol) * 0.0008
                    val outL = tanh(mixL[i] * smoothVol) * 0.92
                    val outR = tanh(mixR[i] * smoothVol) * 0.92
                    buf[i * 2] = (outL * 32767.0).toInt().toShort()
                    buf[i * 2 + 1] = (outR * 32767.0).toInt().toShort()
                }
                track.write(buf, 0, buf.size)

                val finishedCallbacks = mutableListOf<() -> Unit>()
                synchronized(lock) {
                    val iter = voices.iterator()
                    while (iter.hasNext()) {
                        val v = iter.next()
                        if (v.done) {
                            if (activeVoice === v) activeVoice = null
                            v.onFadeDone?.let { finishedCallbacks.add(it) }
                            v.onFadeDone = null
                            iter.remove()
                        }
                    }
                }
                finishedCallbacks.forEach { cb -> mainHandler.post { cb() } }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
            synchronized(lock) {
                if (mixerThread === Thread.currentThread()) {
                    mixerRunning = false
                    mixerThread = null
                }
            }
        }
    }
}
