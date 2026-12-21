package com.phoneuse.organism;
import org.junit.Test;
import static org.junit.Assert.*;
public class MetabolicPolicyTest {
    private Homeostasis.State sample(int battery,int thermal,boolean low) {
        return new Homeostasis().update(new Homeostasis.Vitals(battery,thermal,false,low,false,true,true));
    }
    @Test public void economySkipsHelper() {
        assertFalse(MetabolicPolicy.allowOptionalWork(MetabolicPolicy.Profile.ECONOMY,sample(80,0,false)));
    }
    @Test public void adaptiveAllowsHealthy() {
        assertTrue(MetabolicPolicy.allowOptionalWork(MetabolicPolicy.Profile.ADAPTIVE,sample(80,0,false)));
    }
    @Test public void performanceRespectsThermalPressure() {
        assertFalse(MetabolicPolicy.allowOptionalWork(MetabolicPolicy.Profile.PERFORMANCE,sample(80,3,false)));
    }
    @Test public void memoryPressureReducesBudget() {
        assertEquals(1,MetabolicPolicy.candidateBudget(MetabolicPolicy.Profile.PERFORMANCE,sample(80,0,true)));
    }
    @Test public void healthyProfilesHaveDifferentBudget() {
        assertEquals(3,MetabolicPolicy.candidateBudget(MetabolicPolicy.Profile.ADAPTIVE,sample(80,0,false)));
        assertEquals(5,MetabolicPolicy.candidateBudget(MetabolicPolicy.Profile.PERFORMANCE,sample(80,0,false)));
    }
    @Test public void pollingSlowsWhenConstrained() {
        assertEquals(30000L,MetabolicPolicy.samplingIntervalMs(MetabolicPolicy.Profile.PERFORMANCE,sample(4,0,false)));
        assertEquals(5000L,MetabolicPolicy.samplingIntervalMs(MetabolicPolicy.Profile.PERFORMANCE,sample(80,0,false)));
    }
}
