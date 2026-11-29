package com.voidreclaimer.client.render;

/**
 * The black hole look's shape and motion (black holes Phase 4), as pure functions, so they are unit-tested: the disk's swirling
 * streaks, worked out in double precision from the world's game time; its colour and brightness at each point, taken where each vertex
 * is so neighbouring pieces meet without a seam; and how many quads the full look costs.
 */
public final class BlackHoleShape {
    /**
     * Pieces round the hole, for the disk, its bent image, the shadow and the ring, at the most detail; never fewer than
     * {@link #MIN_SEGMENTS}, as the swirl's 9 streaks a turn would alias and each step would change the pattern.
     */
    static final int SEGMENTS = 128;
    static final int MIN_SEGMENTS = 64;
    /** Bands from the disk's inner edge to its outer one at the most detail, and at the least; and in the bent image of its far side. */
    static final int RINGS = 10;
    static final int MIN_RINGS = 6;
    static final int ARC_RINGS = 4;
    /** The disk's brightness at its hottest is this many times what {@link #brightness} gives. */
    static final float DISK_GAIN = 1.9f;
    /**
     * The spike's disk's axes, unit and square, as {@code BlackHoleDisk} gives them with no yaw: u along x, v level but tilted up a
     * little about x (so a viewer level with the hole still sees the disk's face), and its normal u x v.
     */
    static final float TILT = (float) Math.toRadians(4);
    static final float V_Y = (float) Math.sin(TILT), V_Z = (float) Math.cos(TILT);
    static final float NORMAL_Y = -V_Z, NORMAL_Z = V_Y;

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

    /** The unit axis {@code (ax, ay, az)} along the line of sight to the hole's middle {@code (cx, cy, cz)}, from the camera. */
    public static float along(float cx, float cy, float cz, float ax, float ay, float az) {
        float length = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
        return length < 1e-6f ? 0f : (ax * cx + ay * cy + az * cz) / length;
    }

    /** The spike's disk's u axis (east) along the line of sight to the hole's middle {@code (cx, cy, cz)}, from the camera. */
    public static float alongU(float cx, float cy, float cz) {
        return along(cx, cy, cz, 1f, 0f, 0f);
    }

    /** The spike's disk's v axis along the line of sight to the hole's middle {@code (cx, cy, cz)}, from the camera. */
    public static float alongV(float cx, float cy, float cz) {
        return along(cx, cy, cz, 0f, V_Y, V_Z);
    }

    /**
     * How fast the disk at {@code angle} moves toward the viewer, from -1 (straight away) to 1 (straight at it). The disk turns from u
     * toward v; {@code uView} and {@code vView} are its axes along the line of sight ({@link #alongU}, {@link #alongV}). A point there
     * moves along {@code -u sin + v cos}.
     */
    public static float approach(float angle, float uView, float vView) {
        return (float) (uView * Math.sin(angle) - vView * Math.cos(angle));
    }

    /**
     * Whether the disk at {@code angle} is drawn in front of the shadow: whether it lies on the camera's side of the plane through the
     * hole's middle square to the line of sight to it, which is where the shadow is drawn. By the hole's own line of sight, not the
     * camera's forward, so it holds with the hole off the middle of the screen and with the camera inside the disk; and by the piece's
     * angle alone, since along one angle every band out lies on the same side.
     */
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
     * Fills {@code into} with the disk's brightness at every vertex, for {@code segments} pieces round and {@code rings} bands out:
     * entry {@code k * (rings + 1) + j} is at angle {@code 2 pi k / segments} and {@code j / rings} of the way out. Taken at each vertex's
     * own angle, not a piece's middle, so two neighbouring pieces share their edge's brightness and the disk shows no spokes.
     * {@code into} holds at least {@code (segments + 1) * (rings + 1)}.
     */
    public static void diskBrightness(float[] into, int segments, int rings, double seconds, float uView, float vView) {
        for (int k = 0; k <= segments; k++) {
            float angle = (float) (2 * Math.PI * k / segments);
            float toward = approach(angle, uView, vView);
            for (int j = 0; j <= rings; j++) {
                into[k * (rings + 1) + j] = DISK_GAIN * brightness(angle, (float) j / rings, seconds, toward);
            }
        }
    }

    /** How much of the detail between the least and the most a full look gets: none to 100 pixels of disk radius on screen, all from 400. */
    private static double detail(double pixelRadius) {
        return pixelRadius > 100 ? Math.min(1, (pixelRadius - 100) / 300) : 0;
    }

    /**
     * Pieces round a full look whose disk is {@code pixelRadius} round on screen: from {@link #MIN_SEGMENTS} to {@link #SEGMENTS} in
     * steps of 8, more the bigger, the most from 400 pixels (the page's default, {@code n1128q-bh4-lod}); the least for 0 or NaN.
     */
    public static int fullSegments(double pixelRadius) {
        return fullSegments(pixelRadius, 1.0);
    }

    /** As {@link #fullSegments(double)}, reaching no more than {@code most} (0 to 1) of the way from the least to the most: the quality option's. */
    public static int fullSegments(double pixelRadius, double most) {
        int steps = (SEGMENTS - MIN_SEGMENTS) / 8;
        return MIN_SEGMENTS + 8 * (int) Math.round(steps * Math.min(detail(pixelRadius), Math.max(0, most)));
    }

    /** Bands out from a full look's disk's inner edge, from {@link #MIN_RINGS} to {@link #RINGS} by the same size. */
    public static int rings(double pixelRadius) {
        return rings(pixelRadius, 1.0);
    }

    /** As {@link #rings(double)}, reaching no more than {@code most} of the way: the quality option's. */
    public static int rings(double pixelRadius, double most) {
        return MIN_RINGS + (int) Math.round((RINGS - MIN_RINGS) * Math.min(detail(pixelRadius), Math.max(0, most)));
    }

    /**
     * How strongly the bent image of the far side shows at {@code angle} round the shadow on screen. {@code leftNormal} and
     * {@code upNormal} are the disk's normal along the camera's left and up, not made unit: their length is how far the disk is from
     * face-on, 1 seen edge-on and 0 face-on. Edge-on it is brightest along the normal as seen on screen, over and under the shadow, and
     * faint across it; face-on it is an even ring; between, a blend by the square of that length. Its mean round the ring is the same
     * at every tilt, so turning about the hole neither brightens nor dims it, and nothing swings round when the normal points at the
     * camera.
     */
    public static float arcWeight(float angle, float leftNormal, float upNormal) {
        float tilt = leftNormal * leftNormal + upNormal * upNormal;
        float even = 3f / 8f;
        if (tilt < 1e-12f) {
            return 0.12f + 0.88f * even;
        }
        float over = (float) (Math.cos(angle) * leftNormal + Math.sin(angle) * upNormal);
        // tilt * (over / length)^4, the edge-on lobes scaled by the square of the length.
        float lobes = over * over * over * over / tilt;
        return 0.12f + 0.88f * (lobes + (1f - tilt) * even);
    }

    /** Shadow radii on screen, in pixels, over which a far disc cross-fades into the full look (the page's default, {@code n1128q-bh4-band}). */
    static final double LOOK_FROM_PIXELS = 4, LOOK_BY_PIXELS = 10;
    /**
     * How many black holes, the biggest on screen, may show the full look at once (the page's default, {@code n1128q-bh4-cap}): at the
     * quality option's {@link BlackHoleQuality#HIGH}; its other levels take fewer.
     */
    static final int FULL_LOOKS = 4;

    /**
     * How much of the full look a black hole whose shadow is {@code shadowPixels} round on screen shows, the far disc showing the rest:
     * 0 at {@code low} and under, 1 at {@code high} and over, smoothly between (a smoothstep, so neither end has a kink); 0 for NaN.
     */
    public static double lookWeight(double shadowPixels, double low, double high) {
        if (!(shadowPixels > low)) {
            return 0;
        }
        if (shadowPixels >= high) {
            return 1;
        }
        double t = (shadowPixels - low) / (high - low);
        return t * t * (3 - 2 * t);
    }

    /** {@link #lookWeight} over the page's band. */
    public static double lookWeight(double shadowPixels) {
        return lookWeight(shadowPixels, LOOK_FROM_PIXELS, LOOK_BY_PIXELS);
    }

    /**
     * Which of the black holes in view may show the full look: the {@code cap} whose shadows are biggest on screen ({@code pixels}),
     * ties going by their middles ({@code x}, {@code y}, {@code z}, smaller first), so the pick never flickers between two the same
     * size. Those under the band's low end are never picked, as they would show none of it.
     */
    public static boolean[] pickFull(double[] pixels, double[] x, double[] y, double[] z, int cap) {
        Integer[] order = new Integer[pixels.length];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, java.util.Comparator.<Integer>comparingDouble(i -> -pixels[i]).thenComparingDouble(i -> x[i])
                .thenComparingDouble(i -> y[i]).thenComparingDouble(i -> z[i]));
        boolean[] picked = new boolean[pixels.length];
        for (int n = 0; n < Math.min(cap, order.length); n++) {
            if (pixels[order[n]] > LOOK_FROM_PIXELS) {
                picked[order[n]] = true;
            }
        }
        return picked;
    }

    /** The photon ring's inner edge, where the shadow ends, in shadow radii. */
    static final float RING_INNER = 1.0f;
    /** The glow's least exposure, with the disk across the whole screen (the page's default, {@code n1128q-bh4-exposure}). */
    static final double EXPOSURE_FLOOR = 0.45;

    /**
     * What the full look's disk and bent image are dimmed to as its disk, {@code diskPixels} round, fills a screen {@code screenHeight}
     * pixels tall: 1 while it spans under a fifth of the screen, down smoothly to {@link #EXPOSURE_FLOOR} as it spans all of it, and
     * that floor beyond. The photon ring is not dimmed. 1 for 0 or NaN.
     */
    public static double exposure(double diskPixels, double screenHeight) {
        if (!(diskPixels > 0) || !(screenHeight > 0)) {
            return 1;
        }
        double span = 2 * diskPixels / screenHeight;
        if (span <= 0.2) {
            return 1;
        }
        if (span >= 1) {
            return EXPOSURE_FLOOR;
        }
        double t = (span - 0.2) / 0.8;
        return 1 - (1 - EXPOSURE_FLOOR) * t * t * (3 - 2 * t);
    }

    /** Whether a camera {@code distance} from the middle of a black hole whose shadow is {@code r} round is inside its photon ring. */
    public static boolean insideRing(double distance, double r) {
        return distance < r * RING_INNER;
    }

    /** The quads of one full look: the disk, the bent image, the shadow and the ring. */
    public static int quads(int segments, int rings, int arcRings) {
        return segments * (rings + arcRings + 2);
    }

    /** The quads of one full look at the most detail. */
    public static int quads() {
        return quads(SEGMENTS, RINGS, ARC_RINGS);
    }
}
