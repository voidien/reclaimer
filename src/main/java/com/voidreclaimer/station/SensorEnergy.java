package com.voidreclaimer.station;

/**
 * The energy sums of a block that spends Forge Energy a use at a time, as the Vessel Sensor does a scan (the owner's answer of 2026-11-14,
 * "the Vessel Sensor needs power"). Config-free, so it is unit tested ({@code SensorEnergyTest}).
 */
public final class SensorEnergy {
    private SensorEnergy() {}

    /** How much of {@code offered} a buffer holding {@code stored} of {@code capacity} takes: never below 0, never past full. */
    public static int accepted(int stored, int capacity, int offered) {
        return Math.max(0, Math.min(offered, capacity - stored));
    }

    /** What is left after one use that costs {@code cost}, or -1 when {@code stored} is less: a use is all or nothing. */
    public static int afterUse(int stored, int cost) {
        int price = Math.max(0, cost);
        return stored >= price ? stored - price : -1;
    }
}
