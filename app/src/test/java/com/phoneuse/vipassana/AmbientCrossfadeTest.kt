package com.phoneuse.vipassana

import com.phoneuse.ui.voice.AmbientLoops
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class AmbientCrossfadeTest {

    @Test
    fun equalPowerGains_constantPowerAcrossEntireCurve() {
        for (step in 0..100) {
            val p = step / 100f
            val (outG, inG) = AmbientLoops.equalPowerGains(p)
            assertTrue("outG must be in [0,1]", outG in 0f..1f)
            assertTrue("inG must be in [0,1]", inG in 0f..1f)
            val powerSum = outG * outG + inG * inG
            assertEquals("Equal-power invariant cos^2 + sin^2 == 1 at p=$p", 1.0f, powerSum, 1e-4f)
        }
    }

    @Test
    fun equalPowerGains_boundaryAndMidpointValues() {
        val (out0, in0) = AmbientLoops.equalPowerGains(0f)
        assertEquals(1f, out0, 1e-5f)
        assertEquals(0f, in0, 1e-5f)

        val half = (sqrt(2.0) / 2.0).toFloat()
        val (outMid, inMid) = AmbientLoops.equalPowerGains(0.5f)
        assertEquals(half, outMid, 1e-4f)
        assertEquals(half, inMid, 1e-4f)

        val (out1, in1) = AmbientLoops.equalPowerGains(1f)
        assertEquals(0f, out1, 1e-5f)
        assertEquals(1f, in1, 1e-5f)
    }

    @Test
    fun equalPowerGains_clampsOutOfRangeProgress() {
        val (outNeg, inNeg) = AmbientLoops.equalPowerGains(-0.5f)
        assertEquals(1f, outNeg, 1e-5f)
        assertEquals(0f, inNeg, 1e-5f)

        val (outOver, inOver) = AmbientLoops.equalPowerGains(1.8f)
        assertEquals(0f, outOver, 1e-5f)
        assertEquals(1f, inOver, 1e-5f)
    }

    @Test
    fun computeLoopCrossfadeMs_handlesShortNormalAndInvalidDurations() {
        assertEquals(0L, AmbientLoops.computeLoopCrossfadeMs(0L))
        assertEquals(0L, AmbientLoops.computeLoopCrossfadeMs(-1000L))
        assertEquals(0L, AmbientLoops.computeLoopCrossfadeMs(400L))
        assertEquals(2250L, AmbientLoops.computeLoopCrossfadeMs(9000L))
        assertEquals(3500L, AmbientLoops.computeLoopCrossfadeMs(25750L))
        assertEquals(3500L, AmbientLoops.computeLoopCrossfadeMs(60000L))
    }

    @Test
    fun allExpectedRealAndAmbientLoopsAreMapped() {
        assertTrue("Pine Wind (26) must be mapped in AmbientLoops", AmbientLoops.hasLoop(26))
        assertTrue("Pink noise (4) must be mapped in AmbientLoops", AmbientLoops.hasLoop(4))
        assertTrue("Shamatha Gong (69) must be mapped in AmbientLoops", AmbientLoops.hasLoop(69))
    }
}
