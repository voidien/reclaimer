package com.voidreclaimer.client.sound;

/**
 * How hard a launch pad rumbles underfoot, 0 to 1 (launch-rumble; the ambience plan's fourth loop, the owner's answer n1208k-ambience-launch-later):
 * a winding complex rumbles from {@link #WINDING_LEAST} as its wind-up starts to 1 as it fires, and a launch shakes the pad at full strength,
 * fading out over {@link #BURST_TICKS}. A pad that is still and has not just fired is silent. Pure, so {@code LaunchRumbleTest} tests it; the
 * client reads its controller's synced state into it ({@link AmbienceSounds}).
 */
public final class LaunchRumble {
    /** The rumble as a wind-up starts. */
    public static final float WINDING_LEAST = 0.3f;
    /** How long a launch's shake lasts, in ticks. */
    public static final int BURST_TICKS = 40;

    private LaunchRumble() {}

    /**
     * @param winding          the controller is winding up ({@code LaunchControllerBlockEntity.winding})
     * @param progress         its wind-up, 0 to 1
     * @param ticksSinceLaunch game ticks since its last launch, negative when it has never fired
     */
    public static float strength(boolean winding, float progress, long ticksSinceLaunch) {
        float wind = 0f;
        if (winding) {
            float p = Math.max(0f, Math.min(1f, progress));
            wind = WINDING_LEAST + (1f - WINDING_LEAST) * p * p;
        }
        float burst = 0f;
        if (ticksSinceLaunch >= 0 && ticksSinceLaunch < BURST_TICKS) {
            float k = 1f - (float) ticksSinceLaunch / BURST_TICKS;
            burst = k * k;
        }
        return Math.max(wind, burst);
    }
}
