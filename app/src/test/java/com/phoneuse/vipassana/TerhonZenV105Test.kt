package com.phoneuse.vipassana

import com.phoneuse.ui.chat.SceneImages
import com.phoneuse.ui.voice.OrganismSound
import com.phoneuse.ui.voice.ScienceAudioEngine
import org.junit.Assert.*
import org.junit.Test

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
        val tampered = validOwnerCode.dropLast(1) + if (validOwnerCode.last() == 'w') 'x' else 'w'
        assertNull("Tampered signature must be rejected", TerhonProLicense.verifyCode(tampered))
        assertNull("Empty code must be rejected", TerhonProLicense.verifyCode(""))
        assertNull("Garbage must be rejected", TerhonProLicense.verifyCode("TZEN-INVALID-KEY"))
    }

    @Test
    fun defaultVolume_hasCleanHeadroomWithoutClipping() {
        assertTrue("Default volume must leave headroom <= 0.90f", OrganismSound.DEFAULT_VOLUME <= 0.90f)
        assertTrue("Default volume must not be artificially quiet >= 0.80f", OrganismSound.DEFAULT_VOLUME >= 0.80f)
    }

    @Test
    fun scientificSounds_allPresentAndMapped() {
        assertEquals(95, OrganismSound.SOUNDS.size)
        assertEquals(33, ScienceAudioEngine.Mode.entries.size)
        assertEquals(81, OrganismSound.SOUNDS.count { !it.isProOnly })
        assertEquals(14, OrganismSound.SOUNDS.count { it.isProOnly })
        for (i in 0 until 35) assertFalse("Sound $i must remain Free", OrganismSound.SOUNDS[i].isProOnly)
        for (i in 50 until 95) assertFalse("Sound $i must be Free", OrganismSound.SOUNDS[i].isProOnly)
        for (i in 36 until 50) assertTrue("Sound $i must be Pro-only", OrganismSound.SOUNDS[i].isProOnly)
    }

    @Test
    fun binauralHeadphonesFlag_accurateForTrueBinauralOnly() {
        val expectedHeadphones = setOf(
            "Theta 6 Hz", "Alpha 10 Hz", "Gamma 40 Hz", "Delta 2 Hz", "Schumann 7.83 Hz",
            "SMR 14 Hz Focus", "Deep Theta 4.5 Hz", "Epsilon 0.5 Hz", "40 Hz + Pink Mask",
        )
        for (s in OrganismSound.SOUNDS) {
            if (s.name in expectedHeadphones) {
                assertTrue("${s.name} must require headphones", s.requiresHeadphones)
            } else {
                assertFalse("${s.name} must NOT require headphones", s.requiresHeadphones)
            }
        }
    }

    @Test
    fun photos_strictOneToOneUniquePerSoundAndSilent() {
        assertEquals("Every sound must have its own dedicated photo", OrganismSound.SOUNDS.size, SceneImages.SOUND_PHOTOS.size)
        val allRes = SceneImages.SOUND_PHOTOS.toList() + SceneImages.SILENT_PHOTO
        assertEquals("All 96 photos (95 sounds + Silent) must be 100% unique with ZERO repeats", 96, allRes.toSet().size)
    }
}
