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
    fun defaultVolume_isComfortableNotMax() {
        assertTrue("Default volume must be <= 0.45f", OrganismSound.DEFAULT_VOLUME <= 0.45f)
        assertTrue("Default volume must be >= 0.25f", OrganismSound.DEFAULT_VOLUME >= 0.25f)
    }

    @Test
    fun scientificSounds_allPresentAndMapped() {
        assertEquals(35, OrganismSound.SOUNDS.size)
        assertEquals(22, ScienceAudioEngine.Mode.entries.size)
    }

    @Test
    fun photos_strictOneToOneUniquePerSoundAndSilent() {
        assertEquals("Every sound must have its own dedicated photo", OrganismSound.SOUNDS.size, SceneImages.SOUND_PHOTOS.size)
        val allRes = SceneImages.SOUND_PHOTOS.toList() + SceneImages.SILENT_PHOTO
        assertEquals("All 36 photos (35 sounds + Silent) must be 100% unique with ZERO repeats", 36, allRes.toSet().size)
    }
}
