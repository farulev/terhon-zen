package com.phoneuse.organism
import org.junit.Assert.*
import org.junit.Test
class CapabilityManagerTest {
    @Test fun pixel6(){assertTrue(CapabilityManager.pixelCandidate("Google","Pixel 6"))}
    @Test fun pixel9a(){assertTrue(CapabilityManager.pixelCandidate("Google","Pixel 9a"))}
    @Test fun older(){assertFalse(CapabilityManager.pixelCandidate("Google","Pixel 5"))}
    @Test fun other(){assertFalse(CapabilityManager.pixelCandidate("Samsung","Galaxy A14"))}
}
