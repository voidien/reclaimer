package com.voidreclaimer.client.render;

/**
 * The black hole look's shape and motion (black holes Phase 4), as pure functions, so they are unit-tested: the disk's swirling
 * streaks, worked out in double precision from the world's game time; its colour and brightness at each point, taken where each vertex
 * is so neighbouring pieces meet without a seam; and how many quads the full look costs.
 */
public final class BlackHoleShape {
    /** Pieces round the hole, for the disk, its bent image, the shadow and the ring. */
    static final int SEGMENTS = 128;
    /** Bands from the disk's inner edge to its outer one, and in the bent image of its far side. */
    static final int RINGS = 10;
    static final int ARC_RINGS = 4;
    /** The disk's brightness at its hottest is this many times what {@link #brightness} gives. */
    static final float DISK_GAIN = 1.9f;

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

    /**
     * The disk's colour by how far out, as red, green and blue ({@code channel} 0, 1, 2): white-gold at its hot inner edge
     * ({@code share} 0) to a dim red at its outer edge (1).
     */
    public static float heat(float share, int channel) {
        float t = Math.max(0f, Math.min(1f, share));
        return switch (channel) {
            case 0 -> 1.0f + (0.55f - 1.0f) * t;
            case 1 -> 0.82f + (0.16f - 0.82f) * t;
            default -> 0.55f + (0.04f - 0.55f) * t;
        };
    }

    /**
     * How fast the disk at {@code angle} moves toward the viewer, from -1 (straight away) to 1 (straight at it). The disk lies along its
     * unit axes u and v and turns from u toward v; {@code uView} and {@code vView} are those axes along the line of sight (camera to
     * hole, unit). A point there moves along {@code -u sin + v cos}.
     */
    public static float approach(float angle, float uView, float vView) {
        return (float) (uView * Math.sin(angle) - vView * Math.cos(angle));
    }

    /** Whether the disk at {@code angle} lies on the viewer's side of the hole's middle, so it crosses in front of the shadow. */
    public static boolean nearSide(float angle, float uView, float vView) {
        return uView * Math.cos(angle) + vView * Math.sin(angle) < 0;
    }

    /**
     * How bright the disk is at {@code angle} and {@code share} of the way out: the swirling streaks, falling off outward, and the side
     * turning toward the viewer ({@code approach} near 1) brighter than the side turning away.
     */
    public static float brightness(float angle, float share, double seconds, float approach) {
        float swirl = swirl(angle, share, seconds);
        float fade = (1f - share) * (1f - share) * 0.85f + 0.15f * (1f - share);
        float doppler = 0.55f + 0.45f * approach;
        return swirl * fade * doppler;
    }

    /**
     * Fills {@code into} with the disk's brightness at every vertex: entry {@code k * (RINGS + 1) + j} is at angle
     * {@code 2 pi k / SEGMENTS} and {@code j / RINGS} of the way out. Taken at each vertex's own angle, not a piece's middle, so two
     * neighbouring pieces share their edge's brightness and the disk shows no spokes. {@code into} holds
     * {@code (SEGMENTS + 1) * (RINGS + 1)}.
     */
    public static void diskBrightness(float[] into, double seconds, float uView, float vView) {
        for (int k = 0; k <= SEGMENTS; k++) {
            float angle = (float) (2 * Math.PI * k / SEGMENTS);
            float toward = approach(angle, uView, vView);
            for (int j = 0; j <= RINGS; j++) {
                into[k * (RINGS + 1) + j] = DISK_GAIN * brightness(angle, (float) j / RINGS, seconds, toward);
            }
        }
    }

    /**
     * How strongly the bent image of the far side shows at {@code angle} round the shadow on screen: brightest along the disk's normal
     * as seen there, whose parts along the camera's left and up are {@code leftNormal} and {@code upNormal}, and faint across it.
     */
    public static float arcWeight(float angle, float leftNormal, float upNormal) {
        float over = (float) Math.abs(Math.cos(angle) * leftNormal + Math.sin(angle) * upNormal);
        return 0.12f + 0.88f * over * over * over * over;
    }

    /** The quads of one full look: the disk, the bent image, the shadow and the ring. */
    public static int quads(int segments, int rings, int arcRings) {
        return segments * (rings + arcRings + 2);
    }

    /** The quads of one full look as drawn. */
    public static int quads() {
        return quads(SEGMENTS, RINGS, ARC_RINGS);
    }
}
