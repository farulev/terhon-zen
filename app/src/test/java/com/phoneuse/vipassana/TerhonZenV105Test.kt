package com.phoneuse.vipassana

import com.phoneuse.ui.chat.ScenePhotoBag
import com.phoneuse.ui.voice.OrganismSound
import com.phoneuse.ui.voice.ScienceAudioEngine
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class TerhonZenV105Test {
    private val validOwnerCode =
        "TZEN-VFoBAgLPAAAnEeNb7tEvwrcvm3rZOcu-k9KTzbTCvkvoahCFezM-bR0BXFpDNTU4cHIIPczfiG5mVg1JgBahK69VNu2LLI6EM1w"

    @Test
    fun offlineLicense_validKeyPasses() {
        val info = TerhonProLicense.verifyCode(validOwnerCode)
        assertNotNull("Valid ECDSA P-256 license code must verify offline", info)
        assertEquals(TerhonProLicense.Tier.LIFETIME, info!!.tier)
        assertEquals(10001L, info.serial)
    }

    @Test
    fun offlineLicense_tamperedKeyFails() {
        // Flip one character in signature
        val tampered = validOwnerCode.dropLast(1) + if (validOwnerCode.last() == 'w') 'x' else 'w'
        assertNull("Tampered signature must be rejected", TerhonProLicense.verifyCode(tampered))
        assertNull("Empty code must be rejected", TerhonProLicense.verifyCode(""))
        assertNull("Garbage must be rejected", TerhonProLicense.verifyCode("TZEN-INVALID-KEY"))
        assertNull("Wrong prefix must be rejected", TerhonProLicense.verifyCode("FAKE-" + validOwnerCode.removePrefix("TZEN-")))
    }

    @Test
    fun defaultVolume_isComfortableNotMax() {
        assertTrue("Default volume must be <= 0.45f", OrganismSound.DEFAULT_VOLUME <= 0.45f)
        assertTrue("Default volume must be >= 0.25f", OrganismSound.DEFAULT_VOLUME >= 0.25f)
    }

    @Test
    fun scientificSounds_allPresentAndMapped() {
        val names = OrganismSound.SOUNDS.map { it.name }.toSet()
        assertTrue(names.contains("Delta 2 Hz"))
        assertTrue(names.contains("Theta 6 Hz"))
        assertTrue(names.contains("Alpha 10 Hz"))
        assertTrue(names.contains("Gamma 40 Hz"))
        assertTrue(names.contains("432 Hz Harmonic"))
        assertTrue(names.contains("528 Hz Solfeggio"))
        assertTrue(names.contains("Sacred Om 136.1 Hz"))
        assertTrue(names.contains("Tibetan Singing Bowls"))
        assertTrue(names.contains("4-7-8 Breathing"))
        assertTrue(names.contains("Box Breathing"))
        assertTrue(names.contains("Pink Noise 1/f"))
        assertTrue(names.contains("Brown Noise 1/f²"))
        assertEquals(12, ScienceAudioEngine.Mode.entries.size)
    }

    @Test
    fun photoBag_cyclesAll35WithZeroRepeats() {
        val count = 35
        val bag = ScenePhotoBag(count, Random(42))
        var prev = -1
        repeat(5) { round ->
            val seen = mutableSetOf<Int>()
            repeat(count) {
                val next = bag.next()
                assertTrue("Index out of bounds: " + next, next in 0 until count)
                assertNotEquals("Must never repeat back-to-back across boundary (round " + round + ")", prev, next)
                assertTrue("Duplicate inside round " + round + ": " + next, seen.add(next))
                prev = next
            }
            assertEquals(count, seen.size)
        }
    }
}
