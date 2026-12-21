package com.phoneuse.organism;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;
public class HomeostasisTest {
    private Homeostasis.Vitals v(int b,int t,boolean charging,boolean low,boolean save) {
        return new Homeostasis.Vitals(b,t,charging,low,save,true,true);
    }
    @Test public void thermalAndRecovery() {
        Homeostasis h = new Homeostasis();
        assertEquals(Homeostasis.Mode.DEGRADED,h.update(v(80,3,false,false,false)).mode);
        assertEquals(Homeostasis.Mode.RECOVERY,h.update(v(80,0,false,false,false)).mode);
        assertEquals(Homeostasis.Mode.RECOVERY,h.update(v(80,0,false,false,false)).mode);
        assertEquals(Homeostasis.Mode.NORMAL,h.update(v(80,0,false,false,false)).mode);
    }
    @Test public void batteryAndMemory() {
        Homeostasis h = new Homeostasis();
        assertEquals(Homeostasis.Mode.CONSERVE,h.update(v(15,0,false,false,false)).mode);
        assertEquals(Homeostasis.Mode.DEGRADED,h.update(v(90,0,false,true,false)).mode);
    }
    @Test public void votesAndSideEffects() {
        assertEquals("a",ReasoningPolicy.strictMajority(Arrays.asList("a","b","a")).get());
        assertFalse(ReasoningPolicy.strictMajority(Arrays.asList("a","b","c")).isPresent());
        assertEquals(1,ReasoningPolicy.candidates(ReasoningPolicy.Kind.DEVICE_ACTION,Homeostasis.Mode.NORMAL,5));
        assertEquals(3,ReasoningPolicy.candidates(ReasoningPolicy.Kind.VERIFIABLE_REASONING,Homeostasis.Mode.NORMAL,3));
    }
}
