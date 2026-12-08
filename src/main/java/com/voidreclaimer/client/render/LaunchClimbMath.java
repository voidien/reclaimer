package com.voidreclaimer.client.render;

/**
 * The pure maths of {@link LaunchClimb}, kept apart so it can be tested: how far a launched payload's glint has climbed from the
 * pad towards the sun, how big and how bright it is, at a given age in ticks. Config-free and allocation-free.
 *
 * <p>The glint leaves the muzzle already moving (a Mass Driver fires it) and speeds up as it climbs, fading out over the last
 * part of the climb as the sky's streak takes over.
 */
final class LaunchClimbMath {
    /** How long a climb is seen, in ticks: four seconds. */
    static final float CLIMB_TICKS = 80f;
    /** How far it climbs in that time, in blocks. */
    static final float CLIMB_BLOCKS = 160f;
    /** The share of the climb's mean speed it leaves the muzzle with; the rest comes as it speeds up. */
    static final float START_SPEED = 0.25f;
    /** Ticks it takes to fade in at the muzzle. */
    static final float FADE_IN_TICKS = 3f;
    /** The part of the climb (0 to 1) after which it fades out. */
    static final float FADE_OUT_FROM = 0.6f;
    /** Ghosts drawn behind the glint, and the ticks between two of them. */
    static final int TRAIL = 6;
    static final float TRAIL_GAP = 1.5f;
    /** Half the side of the glint's quad at the muzzle (satellite, truss), and how much it grows for each block climbed. */
    static final float SATELLITE_SIZE = 0.3f;
    static final float TRUSS_SIZE = 0.45f;
    static final float GROWTH_PER_BLOCK = 0.012f;

    private LaunchClimbMath() {}

    /** How far through its climb (0 to 1) a glint of this age is. */
    static float progress(float age) {
        return Math.clamp(age / CLIMB_TICKS, 0f, 1f);
    }

    /** Blocks climbed from the muzzle at this age: a start speed, then speeding up evenly. */
    static float distance(float age) {
        float p = progress(age);
        return CLIMB_BLOCKS * (START_SPEED * p + (1f - START_SPEED) * p * p);
    }

    /** Where the glint is at this age, from the muzzle along the unit direction to the sun; written into {@code out}. */
    static void position(double fromX, double fromY, double fromZ, double dirX, double dirY, double dirZ, float age, double[] out) {
        double d = distance(age);
        out[0] = fromX + dirX * d;
        out[1] = fromY + dirY * d;
        out[2] = fromZ + dirZ * d;
    }

    /** How bright (0 to 1) the glint is at this age: fading in at the muzzle, out towards the end, nothing before or after. */
    static float alpha(float age) {
        if (age < 0f || age > CLIMB_TICKS) {
            return 0f;
        }
        float in = Math.min(age / FADE_IN_TICKS, 1f);
        float p = progress(age);
        float out = p <= FADE_OUT_FROM ? 1f : 1f - (p - FADE_OUT_FROM) / (1f - FADE_OUT_FROM);
        return in * out;
    }

    /** Half the side of the glint's quad at this age: it grows as it climbs, so it stays a few pixels across far off. */
    static float size(boolean truss, float age) {
        return (truss ? TRUSS_SIZE : SATELLITE_SIZE) + GROWTH_PER_BLOCK * distance(age);
    }

    /** Whether a climb this old has anything left to draw, its trail included. */
    static boolean alive(float age) {
        return age <= CLIMB_TICKS + TRAIL * TRAIL_GAP;
    }
}
