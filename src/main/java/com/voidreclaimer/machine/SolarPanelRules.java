package com.voidreclaimer.machine;

/**
 * What a Solar Panel makes and hands on, config-free so it can be unit tested. It makes {@code fePerTick} in deep space's sun,
 * less in proportion in dimmer light and none in the dark ({@link SolarOutput#share}, the trackers' rule), up to its buffer.
 */
public final class SolarPanelRules {
    private SolarPanelRules() {}

    /** Forge Energy made in one tick at an effective sky light of 0 to 15, by a panel facing straight up. */
    public static int gain(int skyLight, int fePerTick) {
        return gain(skyLight, fePerTick, 1f);
    }

    /** Forge Energy made in one tick at an effective sky light of 0 to 15, by a panel whose top faces the sky by {@code facing}, 0 to 1. */
    public static int gain(int skyLight, int fePerTick, float facing) {
        return Math.round(SolarOutput.share(skyLight) * Math.max(0f, Math.min(1f, facing)) * Math.max(0, fePerTick));
    }

    /**
     * How much a panel's top faces the sky, 0 to 1, from the world height part of its up (a unit vector): level gives 1, tilted 60
     * degrees a half, on its side or upside down nothing (the owner's answer of 2026-11-08: the sky, world up, not the low sun).
     */
    public static float facing(double upY) {
        return (float) Math.max(0.0, Math.min(1.0, upY));
    }

    /** The buffer after one tick's gain, never over {@code capacity}. */
    public static int charge(int stored, int gain, int capacity) {
        return (int) Math.max(0, Math.min((long) capacity, (long) Math.max(0, stored) + Math.max(0, gain)));
    }
}
