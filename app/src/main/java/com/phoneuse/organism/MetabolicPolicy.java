package com.phoneuse.organism;

/** User-selectable metabolic profile. Severe resource pressure always wins. */
public final class MetabolicPolicy {
    private MetabolicPolicy() {}
    public enum Profile { ADAPTIVE, ECONOMY, PERFORMANCE }
    public static boolean allowOptionalWork(Profile profile, Homeostasis.State state) {
        return profile != Profile.ECONOMY && state.mode == Homeostasis.Mode.NORMAL;
    }
    public static int candidateBudget(Profile profile, Homeostasis.State state) {
        if (!allowOptionalWork(profile, state)) return 1;
        return profile == Profile.PERFORMANCE ? 5 : 3;
    }
    public static long samplingIntervalMs(Profile profile, Homeostasis.State state) {
        if (state.mode != Homeostasis.Mode.NORMAL || profile == Profile.ECONOMY) return 30000;
        return profile == Profile.PERFORMANCE ? 5000 : 10000;
    }
}
