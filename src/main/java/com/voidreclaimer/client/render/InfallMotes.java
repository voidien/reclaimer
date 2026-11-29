package com.voidreclaimer.client.render;

/**
 * Matter spiralling into a black hole (black holes Phase 4, the owner's "particles"): motes drawn with the full look itself, not through
 * the particle engine, which culls unforced particles past 32 blocks, caps each layer at 16,384 shared with Create, and would leak a
 * custom additive sheet's blend (ImmediatelyFast). Pure, so they are unit-tested.
 *
 * <p>Each mote lives a while (about {@link #LIFE_SECONDS}, each its own), drifting in from {@link #FROM} to {@link #TO} shadow radii,
 * in the disk's plane with a little height, turning the disk's way faster the nearer it is (as the inverse 1.5 power of its distance,
 * as an orbit does), then is born again where it began. It fades in at the start of a life, and reddens and dims as it nears the edge,
 * gone before it is seen to cross (the page's default, {@code n1128q-bh4-mote-end}).
 */
public final class InfallMotes {
    /** Where a mote's life begins and ends, in shadow radii from the middle: inside the disk's outer edge, and just outside its inner one. */
    static final double FROM = 5.8, TO = 1.25;
    /** A mote's life, in seconds, before its own share of up to 30% either way. */
    static final double LIFE_SECONDS = 24;
    /** Its angular speed at one shadow radius, in radians a second: a turn in about 4 seconds at the end of its life. */
    static final double TURN = 2.0;
    /** How far out of the disk's plane it may be, as a share of its distance from the middle. */
    static final double SCATTER = 0.08;
    /** A mote's size across, in shadow radii; one under {@link #MIN_PIXELS} on screen is not drawn. */
    static final double SIZE = 0.05;
    static final double MIN_PIXELS = 1.5;
    /** The most pixels across a mote is drawn at: from half of it, one nearing the camera fades out, so none ever fills the view. */
    static final double MAX_PIXELS = 12;

    private InfallMotes() {}

    /**
     * How many motes a black hole has by the Particles option ({@code particleLevel}: vanilla's 0 All, 1 Decreased, 2 Minimal): 192,
     * 64 and none (the page's default, {@code n1128q-bh4-motes}); none for any other.
     */
    public static int count(int particleLevel) {
        return switch (particleLevel) {
            case 0 -> 192;
            case 1 -> 64;
            default -> 0;
        };
    }

    /**
     * Where mote {@code index} of the black hole {@code seed} is at {@code seconds} of game time, into {@code out}: its distance from the
     * middle (shadow radii), its angle round the disk from u toward v (radians, the disk's own turning), its height along the disk's
     * normal (shadow radii) and how much it shows (0 to 1).
     */
    public static void at(long seed, int index, double seconds, double[] out) {
        long h = mix(seed ^ mix(index * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L));
        double life = LIFE_SECONDS * (0.7 + 0.6 * unit(h));
        double start = unit(mix(h + 1));
        double angle0 = 2 * Math.PI * unit(mix(h + 2));
        double lift = 2 * unit(mix(h + 3)) - 1;
        // How far through this life, in double so it never freezes in an old world.
        double through = seconds / life + start;
        double f = through - Math.floor(through);
        double a = FROM, b = FROM - TO;
        double radius = a - b * f;
        // The angle so far this life: the integral of TURN r^-1.5 over the life, r falling straight from FROM to TO.
        double angle = angle0 + TURN * life * (2 / b) * (1 / Math.sqrt(radius) - 1 / Math.sqrt(a));
        out[0] = radius;
        out[1] = angle % (2 * Math.PI);
        out[2] = SCATTER * radius * lift;
        double in = Math.min(1, f / 0.08);
        double out1 = Math.max(0, Math.min(1, (radius - TO) / 0.8));
        out[3] = in * out1;
    }

    /**
     * A mote's colour {@code radius} shadow radii out, as red, green and blue ({@code channel} 0, 1, 2): warm gold out in the disk,
     * reddening over its last 1.5 shadow radii to a deep red at the end of its life.
     */
    public static float colour(double radius, int channel) {
        double t = Math.max(0, Math.min(1, 1 - (radius - TO) / 1.5));
        return (float) switch (channel) {
            case 0 -> 1.0 + (0.75 - 1.0) * t;
            case 1 -> 0.80 + (0.10 - 0.80) * t;
            default -> 0.50 + (0.02 - 0.50) * t;
        };
    }

    /** Whether a mote of a black hole whose shadow is {@code shadowPixels} round on screen is big enough to draw. */
    public static boolean shows(double shadowPixels) {
        return shadowPixels * SIZE >= MIN_PIXELS;
    }

    /**
     * How much a mote {@code pixels} across on screen shows, by its size alone: whole up to half of {@link #MAX_PIXELS}, then fading
     * smoothly to nothing at it. A mote passing by the camera (which can sit inside the motes' span) would otherwise be drawn as a
     * square across much of the screen.
     */
    public static double nearFade(double pixels) {
        double t = Math.max(0, Math.min(1, (MAX_PIXELS - pixels) / (MAX_PIXELS / 2)));
        return t * t * (3 - 2 * t);
    }

    /** A black hole's motes' seed, from its middle's block, so each black hole's motes are its own. */
    public static long seed(long x, long y, long z) {
        return mix(mix(mix(x) ^ y * 0xC2B2AE3D27D4EB4FL) ^ z * 0x165667B19E3779F9L);
    }

    private static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
