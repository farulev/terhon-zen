package com.phoneuse.organism;

/** Deterministic, process-local regulator; no model calls or background wake locks. */
public final class Homeostasis {
    public enum Mode { NORMAL, CONSERVE, DEGRADED, RECOVERY }
    public static final class Vitals {
        public final int batteryPercent, thermalStatus;
        public final boolean charging, lowMemory, powerSave, online, accessibility;
        public Vitals(int batteryPercent, int thermalStatus, boolean charging, boolean lowMemory,
                      boolean powerSave, boolean online, boolean accessibility) {
            if (batteryPercent < -1 || batteryPercent > 100) throw new IllegalArgumentException("battery");
            this.batteryPercent = batteryPercent; this.thermalStatus = thermalStatus;
            this.charging = charging; this.lowMemory = lowMemory; this.powerSave = powerSave;
            this.online = online; this.accessibility = accessibility;
        }
    }
    public static final class State {
        public final Mode mode;
        public final Vitals vitals;
        public final int parallelism;
        public final boolean deferOptionalWork;
        private State(Mode mode, Vitals v) {
            this.mode = mode; this.vitals = v;
            this.parallelism = mode == Mode.NORMAL ? 2 : 1;
            this.deferOptionalWork = mode != Mode.NORMAL;
        }
    }
    private Mode mode = Mode.NORMAL;
    private int healthySamples = 0;
    public synchronized State update(Vitals v) {
        Mode target = v.lowMemory || v.thermalStatus >= 3 || (!v.charging && v.batteryPercent >= 0 && v.batteryPercent <= 5)
            ? Mode.DEGRADED
            : v.powerSave || v.thermalStatus == 2 || (!v.charging && v.batteryPercent >= 0 && v.batteryPercent <= 20)
            ? Mode.CONSERVE : Mode.NORMAL;
        if (target != Mode.NORMAL) {
            healthySamples = 0;
            mode = target;
        } else if (mode != Mode.NORMAL) {
            healthySamples++;
            mode = healthySamples >= 3 ? Mode.NORMAL : Mode.RECOVERY;
        }
        return new State(mode, v);
    }
}
