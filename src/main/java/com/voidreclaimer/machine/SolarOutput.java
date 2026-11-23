package com.voidreclaimer.machine;

/**
 * What the Solar Tracker gives for the sunlight it sees, config-free so it can be unit tested. Deep space's distant sun
 * ({@link #FULL_SKY_LIGHT}, what {@code BackupCoreBlockEntity.skyLight} reads there) counts as full sun; less light gives less in
 * proportion, and none gives nothing. Brighter light (a day on Ruined Earth) gives no more than full.
 */
public final class SolarOutput {
    /** The effective sky light deep space gives, and the light at which a tracker gives its full output. */
    public static final int FULL_SKY_LIGHT = 10;

    private SolarOutput() {}

    /**
     * How much vanilla darkens the sky at a time of day with no rain and no thunder, 0 at noon to 11 at midnight: its own sum
     * ({@code Level.updateSkyBrightness}) with both left out. Deep space reads its sun by this (the owner's answer of 2026-11-23,
     * n1123h-space-rain-sun): vanilla's weather runs there unseen, and a storm took a fifth off every panel and tracker.
     *
     * @param timeOfDay the level's time of day, 0 to 1 ({@code Level.getTimeOfDay})
     */
    public static int clearSkyDarken(float timeOfDay) {
        double sun = 0.5 + 2.0 * net.minecraft.util.Mth.clamp((double) net.minecraft.util.Mth.cos(timeOfDay * (float) (Math.PI * 2)), -0.25, 0.25);
        return (int) ((1.0 - sun) * 11.0);
    }

    /** The share of full output, 0 to 1, for an effective sky light of 0 to 15. */
    public static float share(int skyLight) {
        return Math.max(0, Math.min(FULL_SKY_LIGHT, skyLight)) / (float) FULL_SKY_LIGHT;
    }

    /** The speed it turns at: {@code rpm} in any light, 0 in the dark. */
    public static float speed(int skyLight, int rpm) {
        return skyLight > 0 ? rpm : 0f;
    }

    /** The stress it gives, in whole SU, for {@code maxStress} in full sun: the light's share of it, as the readout says it. */
    public static int stress(int skyLight, double maxStress) {
        return (int) Math.round(share(skyLight) * Math.max(0.0, maxStress));
    }

    /** Stress capacity per RPM, so the network gets {@code share(skyLight) * maxStress} SU at {@code rpm}. */
    public static float capacityPerRpm(int skyLight, double maxStress, int rpm) {
        return rpm <= 0 ? 0f : (float) (share(skyLight) * maxStress / rpm);
    }
}
