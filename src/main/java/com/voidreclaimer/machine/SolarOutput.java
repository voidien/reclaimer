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

    /** The share of full output, 0 to 1, for an effective sky light of 0 to 15. */
    public static float share(int skyLight) {
        return Math.max(0, Math.min(FULL_SKY_LIGHT, skyLight)) / (float) FULL_SKY_LIGHT;
    }

    /** The speed it turns at: {@code rpm} in any light, 0 in the dark. */
    public static float speed(int skyLight, int rpm) {
        return skyLight > 0 ? rpm : 0f;
    }

    /** Stress capacity per RPM, so the network gets {@code share(skyLight) * maxStress} SU at {@code rpm}. */
    public static float capacityPerRpm(int skyLight, double maxStress, int rpm) {
        return rpm <= 0 ? 0f : (float) (share(skyLight) * maxStress / rpm);
    }
}
