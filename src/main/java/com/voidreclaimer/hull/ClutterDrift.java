package com.voidreclaimer.hull;

/**
 * Where a thing adrift in its block is and how it is turned at a time: a slow wander round the middle and a slower turn, a different one for each block.
 * Pure (unit-tested in {@code ClutterDriftTest}): nothing is kept or sent, so every player sees the same.
 *
 * @param x     how far it is off the middle of its block, in blocks, as {@code y} and {@code z}
 * @param yaw   how far round it has turned, in degrees
 * @param pitch how far it leans one way, in degrees, and {@code roll} the other
 */
public record ClutterDrift(float x, float y, float z, float yaw, float pitch, float roll) {
    /** The furthest it goes off the middle along any axis: no look, however turned, then leaves its block. */
    public static final float REACH = 0.09f;
    /** The furthest it leans, in degrees. */
    public static final float LEAN = 24f;
    /** Ticks for one whole turn. */
    private static final double TURN = 1800;
    /** The periods of its wander, in ticks: no two alike, so it never seems to repeat. */
    private static final double[] WANDER = {470, 610, 550};
    private static final double[] LEANS = {730, 890};

    /** The drift of the thing whose block has {@code seed}, at {@code ticks} of the game's time. */
    public static ClutterDrift at(long seed, double ticks) {
        double way = (seed >> 32 & 1) == 0 ? 1 : -1;
        return new ClutterDrift(wave(seed, 0, ticks / WANDER[0], REACH), wave(seed, 1, ticks / WANDER[1], REACH), wave(seed, 2, ticks / WANDER[2], REACH),
                (float) (360 * wrapped(ticks / TURN * way + part(seed, 3))), wave(seed, 4, ticks / LEANS[0], LEAN), wave(seed, 5, ticks / LEANS[1], LEAN));
    }

    /** How the same thing lies where there is gravity: on the floor of its block, turned its own way. */
    public static float lyingYaw(long seed) {
        return (float) (360 * part(seed, 3));
    }

    private static float wave(long seed, int which, double turns, float most) {
        return (float) (most * Math.sin(2 * Math.PI * wrapped(turns + part(seed, which))));
    }

    private static double wrapped(double turns) {
        return turns - Math.floor(turns);
    }

    /** One of a block's own numbers, 0 to 1. */
    private static double part(long seed, int which) {
        long mixed = (seed + 0x9E3779B97F4A7C15L * (which + 1)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ mixed >>> 30) * 0x94D049BB133111EBL;
        return ((mixed ^ mixed >>> 31) >>> 11) * 0x1.0p-53;
    }
}
