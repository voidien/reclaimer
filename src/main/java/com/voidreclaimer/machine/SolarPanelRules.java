package com.voidreclaimer.machine;

/**
 * What a Solar Panel makes and hands on, config-free so it can be unit tested. It makes {@code fePerTick} in deep space's sun,
 * less in proportion in dimmer light and none in the dark ({@link SolarOutput#share}, the trackers' rule), up to its buffer.
 */
public final class SolarPanelRules {
    private SolarPanelRules() {}

    /** Forge Energy made in one tick at an effective sky light of 0 to 15. */
    public static int gain(int skyLight, int fePerTick) {
        return Math.round(SolarOutput.share(skyLight) * Math.max(0, fePerTick));
    }

    /** The buffer after one tick's gain, never over {@code capacity}. */
    public static int charge(int stored, int gain, int capacity) {
        return (int) Math.max(0, Math.min((long) capacity, (long) Math.max(0, stored) + Math.max(0, gain)));
    }
}
