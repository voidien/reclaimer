package com.voidreclaimer.client.render;

/**
 * The black hole look's shape and motion (black holes Phase 4), as pure functions, so they are unit-tested: here the disk's swirling
 * streaks, worked out in double precision from the world's game time.
 */
public final class BlackHoleShape {
    private BlackHoleShape() {}

    /**
     * The world's game time in seconds, in a double: a float loses the tick's fraction after a few days of world time, and the swirl
     * would step.
     */
    public static double seconds(long gameTime, float partialTick) {
        return (gameTime + (double) partialTick) / 20.0;
    }

    /**
     * How bright the streaks make a piece of the disk at {@code angle} (radians round it) and {@code share} of the way out, at
     * {@code seconds}: from 0.44 to 1, swirling inward, faster near the middle. In double precision with {@link Math#sin}: vanilla's
     * {@code Mth.sin} reads a table by {@code (int) (value * 10430.378)}, which stops at the largest int once the phase passes about
     * 206,000, after about six hours of world time for the inner streaks, and the swirl froze.
     */
    public static float swirl(float angle, float share, double seconds) {
        double phase = 9.0 * angle - seconds * (3.2 / (0.35 + share)) + share * 11.0;
        return (float) (0.72 + 0.28 * Math.sin(phase % (2 * Math.PI)));
    }
}
