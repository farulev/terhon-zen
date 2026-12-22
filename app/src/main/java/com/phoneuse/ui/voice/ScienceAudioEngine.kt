package com.phoneuse.ui.voice

import android.content.Context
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
        BREATH_478(19, isBreathPacer = true),
        BREATH_BOX(20, isBreathPacer = true),
        DELTA_2HZ(21, binaural = true),
        DRONE_432HZ(22),
        SOLFEGGIO_528HZ(23),
        OM_136HZ(24),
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
        VIPASSANA_BODY_SCAN(58, isBreathPacer = true),
        METTA_BHAVANA(59, isBreathPacer = true),
        ZEN_COUNTING(60, isBreathPacer = true),
        COHERENT_BREATH(61, isBreathPacer = true),
        VIPASSANA_BELL_5M(66, isBreathPacer = true),
        NADI_SHODHANA(67, isBreathPacer = true),
        PHYS_SIGH(68, isBreathPacer = true),
        WALKING_MED(70, isBreathPacer = true),
        GAMMA_40_PULSE(71),
        ALPHA_10_ISO(72);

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
        private var lastBellSlot = -1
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
                                    c < 4.0 -> {
                                        val rem = (4 - c.toInt()).coerceIn(1, 4)
                                        if (ru) "Вдох · $rem" else "Inhale · $rem"
                                    }
                                    c < 11.0 -> {
                                        val rem = (11 - c.toInt()).coerceIn(1, 7)
                                        if (ru) "Задержка · $rem" else "Hold · $rem"
                                    }
                                    else -> {
                                        val rem = (19 - c.toInt()).coerceIn(1, 8)
                                        if (ru) "Выдох · $rem" else "Exhale · $rem"
                                    }
                                }
                            }
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.020) * 0.992
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.020) * 0.992
                            val freq = when {
                                c < 4.0 -> 108.0 + 44.0 * level
                                c < 11.0 -> 152.0
                                else -> 98.0 + 54.0 * level
                            }
                            val holdShimmer = if (c in 4.0..11.0) 0.055 * (0.65 + 0.35 * sin(2.0 * PI * 0.6 * (c - 4.0))) * sin(2.0 * PI * 304.0 * t) else 0.0
                            val airAmp = when {
                                c < 4.0 -> 0.14 + 0.28 * level
                                c < 11.0 -> 0.04
                                else -> 0.10 + 0.34 * level
                            }
                            val cueDt = when {
                                c < 0.35 -> c
                                c in 4.0..4.35 -> c - 4.0
                                c in 11.0..11.35 -> c - 11.0
                                else -> -1.0
                            }
                            val cue = if (cueDt >= 0.0) {
                                val cf = if (c < 4.0) 320.0 else if (c < 11.0) 390.0 else 260.0
                                0.16 * exp(-cueDt * 18.0) * (0.7 * sin(2.0 * PI * cf * cueDt) + 0.3 * sin(2.0 * PI * (cf * 2.1) * cueDt))
                            } else 0.0
                            val padAmp = 0.09 + 0.15 * level
                            left = padAmp * (0.68 * sin(2.0 * PI * freq * t) + 0.22 * sin(2.0 * PI * (freq * 1.5) * t) + 0.10 * sin(2.0 * PI * (freq * 0.5) * t)) + holdShimmer + brownL * airAmp + cue
                            right = padAmp * (0.68 * sin(2.0 * PI * (freq + 0.45) * t) + 0.22 * sin(2.0 * PI * (freq * 1.5 + 0.3) * t) + 0.10 * sin(2.0 * PI * (freq * 0.5) * t)) + holdShimmer + brownR * airAmp + cue
                        }
                        Mode.BREATH_BOX -> {
                            val c = t % 16.0
                            val corner = (c / 4.0).toInt().coerceIn(0, 3)
                            val inCorner = c - corner * 4.0
                            val level = when (corner) {
                                0 -> 0.5 - 0.5 * cos(PI * inCorner / 4.0)
                                1 -> 1.0
                                2 -> 0.5 + 0.5 * cos(PI * inCorner / 4.0)
                                else -> 0.0
                            }
                            if (i == 0 && isActiveVoice) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                val rem = (4 - inCorner.toInt()).coerceIn(1, 4)
                                breathPhaseLabel.value = when (corner) {
                                    0 -> if (ru) "Вдох · $rem" else "Inhale · $rem"
                                    1 -> if (ru) "Пауза · $rem" else "Hold · $rem"
                                    2 -> if (ru) "Выдох · $rem" else "Exhale · $rem"
                                    else -> if (ru) "Пауза · $rem" else "Hold · $rem"
                                }
                            }
                            val chimeFreq = when (corner) {
                                0 -> 261.63
                                1 -> 392.00
                                2 -> 329.63
                                else -> 261.63
                            }
                            val chime = if (inCorner < 1.8) {
                                val envC = exp(-inCorner * 2.8)
                                0.17 * envC * (0.65 * sin(2.0 * PI * chimeFreq * inCorner) + 0.25 * sin(2.0 * PI * (chimeFreq * 2.756) * inCorner) + 0.10 * sin(2.0 * PI * (chimeFreq * 2.0) * inCorner))
                            } else 0.0
                            val secFrac = inCorner - inCorner.toInt()
                            val tick = if (inCorner >= 0.9 && secFrac < 0.06) 0.035 * exp(-secFrac * 65.0) * sin(2.0 * PI * 740.0 * secFrac) else 0.0
                            val fluteFreq = 220.0 + 41.6 * level
                            val fluteAmp = if (corner == 3) 0.025 else (0.045 + 0.10 * level)
                            left = fluteAmp * sin(2.0 * PI * fluteFreq * t) + chime + tick
                            right = fluteAmp * sin(2.0 * PI * (fluteFreq + 0.8) * t) + chime * 0.94 + tick
                        }
                        Mode.ANAPANA_BREATH -> {
                            val c = t % 10.0
                            val level = if (c < 5.0) 0.5 - 0.5 * cos(PI * c / 5.0) else 0.5 + 0.5 * cos(PI * (c - 5.0) / 5.0)
                            if (i == 0 && isActiveVoice) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = if (c < 5.0) {
                                    val rem = (5 - c.toInt()).coerceIn(1, 5)
                                    if (ru) "Анапана · Вдох · $rem" else "Anapana · Inhale · $rem"
                                } else {
                                    val rem = (10 - c.toInt()).coerceIn(1, 5)
                                    if (ru) "Анапана · Выдох · $rem" else "Anapana · Exhale · $rem"
                                }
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
                        Mode.VIPASSANA_BODY_SCAN -> {
                            val regionSec = 18.0
                            val regionIdx = ((t / regionSec).toInt()) % 7
                            val inRegion = t % regionSec
                            val slowBreath = 0.5 - 0.5 * cos(2.0 * PI * t / 10.0)
                            if (i == 0 && isActiveVoice) {
                                breathLevel.floatValue = slowBreath.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                val rem = (regionSec.toInt() - inRegion.toInt()).coerceIn(1, 18)
                                val regionName = when (regionIdx) {
                                    0 -> if (ru) "Макушка" else "Crown"
                                    1 -> if (ru) "Лицо" else "Face"
                                    2 -> if (ru) "Плечи" else "Shoulders"
                                    3 -> if (ru) "Руки" else "Arms"
                                    4 -> if (ru) "Торс" else "Torso"
                                    5 -> if (ru) "Ноги" else "Legs"
                                    else -> if (ru) "Всё тело" else "Whole Body"
                                }
                                breathPhaseLabel.value = "$regionName · $rem"
                            }
                            val bell = if (inRegion < 4.5) 0.18 * exp(-inRegion * 0.85) * (0.62 * sin(2.0 * PI * 256.0 * inRegion) + 0.26 * sin(2.0 * PI * 706.0 * inRegion) + 0.12 * sin(2.0 * PI * 512.0 * inRegion)) else 0.0
                            val drone = (0.075 + 0.035 * slowBreath) * (0.72 * sin(2.0 * PI * 128.0 * t) + 0.28 * sin(2.0 * PI * 192.0 * t))
                            left = drone + bell
                            right = drone * 0.98 + bell * 0.95
                        }
                        Mode.METTA_BHAVANA -> {
                            val stepSec = 16.0
                            val stepIdx = ((t / stepSec).toInt()) % 4
                            val inStep = t % stepSec
                            val breath = 0.5 - 0.5 * cos(2.0 * PI * t / 11.0)
                            if (i == 0 && isActiveVoice) {
                                breathLevel.floatValue = breath.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = when (stepIdx) {
                                    0 -> if (ru) "Метта · Покой себе" else "Metta · Peace to Self"
                                    1 -> if (ru) "Метта · Доброта близким" else "Metta · Loved Ones"
                                    2 -> if (ru) "Метта · Мир всем существам" else "Metta · All Beings"
                                    else -> if (ru) "Метта · Безграничная доброта" else "Metta · Boundless Kindness"
                                }
                            }
                            val chime = if (inStep < 3.5) 0.12 * exp(-inStep * 1.1) * sin(2.0 * PI * 528.0 * inStep) else 0.0
                            val amp = 0.09 + 0.06 * breath
                            left = amp * (0.55 * sin(2.0 * PI * 174.0 * t) + 0.30 * sin(2.0 * PI * 261.6 * t) + 0.15 * sin(2.0 * PI * 329.6 * t)) + chime
                            right = amp * (0.55 * sin(2.0 * PI * 174.5 * t) + 0.30 * sin(2.0 * PI * 262.1 * t) + 0.15 * sin(2.0 * PI * 330.0 * t)) + chime * 0.94
                        }
                        Mode.ZEN_COUNTING -> {
                            val breathDur = 12.0
                            val countNum = (((t / breathDur).toInt()) % 10) + 1
                            val c = t % breathDur
                            val level = when {
                                c < 4.0 -> 0.5 - 0.5 * cos(PI * c / 4.0)
                                c < 6.0 -> 1.0
                                else -> 0.5 + 0.5 * cos(PI * (c - 6.0) / 6.0)
                            }
                            if (i == 0 && isActiveVoice) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = when {
                                    c < 4.0 -> {
                                        val rem = (4 - c.toInt()).coerceIn(1, 4)
                                        if (ru) "Счёт $countNum/10 · Вдох · $rem" else "Breath $countNum/10 · Inhale · $rem"
                                    }
                                    c < 6.0 -> {
                                        val rem = (6 - c.toInt()).coerceIn(1, 2)
                                        if (ru) "Счёт $countNum/10 · Пауза · $rem" else "Breath $countNum/10 · Pause · $rem"
                                    }
                                    else -> {
                                        val rem = (12 - c.toInt()).coerceIn(1, 6)
                                        if (ru) "Счёт $countNum/10 · Выдох · $rem" else "Breath $countNum/10 · Exhale · $rem"
                                    }
                                }
                            }
                            brownL = (brownL + rng.nextDouble(-1.0, 1.0) * 0.018) * 0.992
                            brownR = (brownR + rng.nextDouble(-1.0, 1.0) * 0.018) * 0.992
                            val bell = if (c < 1.6) 0.14 * exp(-c * 2.4) * sin(2.0 * PI * (if (countNum == 1) 432.0 else 324.0) * c) else 0.0
                            val freq = 136.1 + 28.0 * level
                            val tone = (0.06 + 0.08 * level) * sin(2.0 * PI * freq * t)
                            left = tone + brownL * (0.08 + 0.22 * level) + bell
                            right = tone + brownR * (0.08 + 0.22 * level) + bell * 0.95
                        }
                        Mode.COHERENT_BREATH -> {
                            val c = t % 11.0
                            val level = if (c < 5.5) 0.5 - 0.5 * cos(PI * c / 5.5) else 0.5 + 0.5 * cos(PI * (c - 5.5) / 5.5)
                            if (i == 0 && isActiveVoice) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = if (c < 5.5) {
                                    val rem = (5.5 - c).coerceIn(0.1, 5.5)
                                    val txtSec = String.format("%.1f", rem)
                                    if (ru) "Вдох · $txtSec с" else "Inhale · $txtSec s"
                                } else {
                                    val rem = (11.0 - c).coerceIn(0.1, 5.5)
                                    val txtSec = String.format("%.1f", rem)
                                    if (ru) "Выдох · $txtSec с" else "Exhale · $txtSec s"
                                }
                            }
                            val freq = 174.0 + 43.5 * level
                            val amp = 0.08 + 0.14 * level
                            left = amp * (0.70 * sin(2.0 * PI * freq * t) + 0.30 * sin(2.0 * PI * (freq * 1.5) * t))
                            right = amp * (0.70 * sin(2.0 * PI * (freq + 0.5) * t) + 0.30 * sin(2.0 * PI * (freq * 1.5 + 0.3) * t))
                        }
                        Mode.VIPASSANA_BELL_5M -> {
                            val interval = 300.0
                            val slot = (t / interval).toInt()
                            val inSlot = t % interval
                            val remSec = (interval - inSlot).toInt().coerceIn(0, 300)
                            if (i == 0 && isActiveVoice) {
                                if (slot != lastBellSlot) {
                                    lastBellSlot = slot
                                    appContext?.let { AmbientLoops.playBellCue(it) }
                                }
                                breathLevel.floatValue = if (inSlot < 6.0) (1.0 - inSlot / 6.0).toFloat() else 0.12f
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                val mm = remSec / 60
                                val ss = remSec % 60
                                val clock = String.format("%d:%02d", mm, ss)
                                breathPhaseLabel.value = if (inSlot < 5.0) {
                                    if (ru) "Колокол · Тихая практика" else "Bell · Silent Sitting"
                                } else {
                                    if (ru) "Тишина · до колокола $clock" else "Silence · Next bell $clock"
                                }
                            }
                            left = 0.0
                            right = 0.0
                        }
                        Mode.NADI_SHODHANA -> {
                            // 24s cycle: Left Inhale 4s, Hold 4s, Right Exhale 4s, Right Inhale 4s, Hold 4s, Left Exhale 4s
                            val c = t % 24.0
                            val phase = (c / 4.0).toInt().coerceIn(0, 5)
                            val pT = c % 4.0
                            val level = when (phase) {
                                0, 3 -> 0.5 - 0.5 * cos(PI * pT / 4.0)
                                1, 4 -> 1.0
                                else -> 0.5 + 0.5 * cos(PI * pT / 4.0)
                            }
                            if (i == 0 && isActiveVoice) {
                                val slot = (t / 12.0).toInt()
                                if (slot != lastBellSlot) {
                                    lastBellSlot = slot
                                    appContext?.let { AmbientLoops.playBellCue(it, gainScale = 0.35f) }
                                }
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                val rem = (4 - pT.toInt()).coerceIn(1, 4)
                                breathPhaseLabel.value = when (phase) {
                                    0 -> if (ru) "Левая ноздря · Вдох · $rem" else "Left Nostril · Inhale · $rem"
                                    1 -> if (ru) "Задержка · $rem" else "Hold · $rem"
                                    2 -> if (ru) "Правая ноздря · Выдох · $rem" else "Right Nostril · Exhale · $rem"
                                    3 -> if (ru) "Правая ноздря · Вдох · $rem" else "Right Nostril · Inhale · $rem"
                                    4 -> if (ru) "Задержка · $rem" else "Hold · $rem"
                                    else -> if (ru) "Левая ноздря · Выдох · $rem" else "Left Nostril · Exhale · $rem"
                                }
                            }
                            val freq = 174.0 + 36.0 * level
                            val amp = 0.05 + 0.09 * level
                            val panL = if (phase in listOf(0, 5)) 1.0 else 0.72
                            val panR = if (phase in listOf(2, 3)) 1.0 else 0.72
                            val tone = amp * (0.75 * sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * freq * 1.5 * t))
                            left = tone * panL
                            right = tone * panR
                        }
                        Mode.PHYS_SIGH -> {
                            // Stanford / Balban et al. 2023: Inhale 2.5s + Top-up Inhale 1.5s + Long Exhale 6.0s = 10.0s
                            val c = t % 10.0
                            val level = when {
                                c < 2.5 -> 0.72 * (0.5 - 0.5 * cos(PI * c / 2.5))
                                c < 4.0 -> 0.72 + 0.28 * (0.5 - 0.5 * cos(PI * (c - 2.5) / 1.5))
                                else -> 0.5 + 0.5 * cos(PI * (c - 4.0) / 6.0)
                            }
                            if (i == 0 && isActiveVoice) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = when {
                                    c < 2.5 -> {
                                        val rem = String.format("%.1f", (2.5 - c).coerceIn(0.1, 2.5))
                                        if (ru) "Вдох · $rem с" else "Inhale · $rem s"
                                    }
                                    c < 4.0 -> {
                                        val rem = String.format("%.1f", (4.0 - c).coerceIn(0.1, 1.5))
                                        if (ru) "Довдох · $rem с" else "Top-up Inhale · $rem s"
                                    }
                                    else -> {
                                        val rem = String.format("%.1f", (10.0 - c).coerceIn(0.1, 6.0))
                                        if (ru) "Длинный выдох · $rem с" else "Long Exhale · $rem s"
                                    }
                                }
                            }
                            val freq = 160.0 + 48.0 * level
                            val amp = 0.06 + 0.11 * level
                            left = amp * sin(2.0 * PI * freq * t)
                            right = amp * sin(2.0 * PI * (freq + 0.4) * t)
                        }
                        Mode.WALKING_MED -> {
                            // Chankrama mindful walking: 6s per step (Lift 2s, Move 2s, Place 2s)
                            val c = t % 6.0
                            val phase = (c / 2.0).toInt().coerceIn(0, 2)
                            val pT = c % 2.0
                            val level = when (phase) {
                                0 -> 0.5 - 0.5 * cos(PI * pT / 2.0)
                                1 -> 0.85
                                else -> 0.5 + 0.5 * cos(PI * pT / 2.0)
                            }
                            if (i == 0 && isActiveVoice) {
                                breathLevel.floatValue = level.toFloat()
                                val ru = com.phoneuse.i18n.Lang.tag == "ru"
                                breathPhaseLabel.value = when (phase) {
                                    0 -> if (ru) "Подъём стопы" else "Lift Foot"
                                    1 -> if (ru) "Плавный перенос" else "Move Slowly"
                                    else -> if (ru) "Мягкая опора" else "Place Gently"
                                }
                            }
                            // Gentle soft wooden mokugyo tap at step placement (phase 2 start)
                            val mokugyo = if (phase == 2 && pT < 0.25) {
                                0.16 * exp(-pT * 22.0) * (0.7 * sin(2.0 * PI * 310.0 * pT) + 0.3 * sin(2.0 * PI * 625.0 * pT))
                            } else 0.0
                            left = mokugyo
                            right = mokugyo * 0.96
                        }
                        Mode.GAMMA_40_PULSE -> {
                            // MIT GENUS-style gentle 40 Hz amplitude-modulated auditory entrainment (no headphones required)
                            val mod = 0.55 + 0.45 * sin(2.0 * PI * 40.0 * t)
                            val carrier = 0.65 * sin(2.0 * PI * 200.0 * t) + 0.25 * sin(2.0 * PI * 400.0 * t) + 0.10 * sin(2.0 * PI * 300.0 * t)
                            val sig = 0.16 * mod * carrier
                            left = sig
                            right = sig
                        }
                        Mode.ALPHA_10_ISO -> {
                            // Gentle 10 Hz ASSR isochronic calm-focus entrainment (no headphones required)
                            val mod = 0.50 + 0.50 * sin(2.0 * PI * 10.0 * t)
                            val smoothMod = mod * mod
                            val carrier = 0.70 * sin(2.0 * PI * 216.0 * t) + 0.30 * sin(2.0 * PI * 324.0 * t)
                            val sig = 0.17 * (0.25 + 0.75 * smoothMod) * carrier
                            left = sig
                            right = sig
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
    @Volatile private var appContext: Context? = null
    fun setAppContext(c: Context) { appContext = c.applicationContext }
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
