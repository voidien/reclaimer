package com.voidreclaimer.blackhole;

/**
 * Each black hole's own disk plane (black holes Phase 4): which way its accretion disk lies, how far it tips and which way it turns, from a hash of its middle's
 * whole-block coordinates, so the same black hole always looks the same and two black holes face their own ways. Pure and common, with
 * nothing of the client in it, so a later phase (an orbit's plane, the Helm) can tell the same plane with nothing sent or saved. As the
 * middles come from the region grid (`BlackHoleField`), a change to the region config moves the black holes and so turns their disks.
 *
 * <p>The disk lies along two unit axes, u and v, square to each other, and turns from u toward v. Before its yaw, u is east (+x) and v
 * is south (+z) tilted up by {@link #tilt}, 2 to 20 degrees, so from level flight a disk is seen nearly edge-on, its face showing a little
 * on one and more on another. The yaw turns both about the vertical. A spin of -1 turns v round, so the disk lies in the same plane but turns the other way.
 */
public final class BlackHoleDisk {
    /** A black hole's tilt, in degrees, seeded from its middle between these (the owner's answer of 2026-11-28, {@code n1128q-bh4-tilt}). */
    public static final double TILT_MIN_DEGREES = 2.0;
    public static final double TILT_MAX_DEGREES = 20.0;
    /** The spike's tilt, which a preview black hole takes when its command gives none. */
    public static final double SPIKE_TILT_DEGREES = 4.0;

    private final double yaw;
    private final double tilt;
    private final int spin;
    private final double ux, uy, uz, vx, vy, vz;

    /**
     * A disk turned {@code yawDegrees} about the vertical, tilted {@code tiltDegrees} (clamped to 0 to 90) and turning one way or the
     * other ({@code spin} 1 or -1; any other value counts as 1).
     */
    public BlackHoleDisk(double yawDegrees, double tiltDegrees, int spin) {
        this.yaw = ((yawDegrees % 360) + 360) % 360;
        this.tilt = Math.max(0, Math.min(90, tiltDegrees));
        this.spin = spin == -1 ? -1 : 1;
        double psi = Math.toRadians(this.yaw), t = Math.toRadians(this.tilt);
        double cosPsi = Math.cos(psi), sinPsi = Math.sin(psi);
        // The yaw turns (x, z) to (x cos + z sin, -x sin + z cos).
        ux = cosPsi;
        uy = 0;
        uz = -sinPsi;
        vx = this.spin * Math.cos(t) * sinPsi;
        vy = this.spin * Math.sin(t);
        vz = this.spin * Math.cos(t) * cosPsi;
    }

    /** The disk of the black hole whose middle is in the block at {@code (x, y, z)}. */
    public static BlackHoleDisk of(long x, long y, long z) {
        long h = mix(x * 0x9E3779B97F4A7C15L);
        h = mix(h ^ y * 0xC2B2AE3D27D4EB4FL);
        h = mix(h ^ z * 0x165667B19E3779F9L);
        double yaw = (h >>> 11) * 0x1.0p-53 * 360.0;
        int spin = (mix(h) & 1L) == 0 ? 1 : -1;
        // Its own stir of the hash, so the yaw and spin are each hole's as before.
        double tilt = TILT_MIN_DEGREES + (mix(h ^ 0x632BE59BD9B4E019L) >>> 11) * 0x1.0p-53 * (TILT_MAX_DEGREES - TILT_MIN_DEGREES);
        return new BlackHoleDisk(yaw, tilt, spin);
    }

    /** The disk of the black hole whose middle is at {@code (x, y, z)}, by the block it is in. */
    public static BlackHoleDisk of(double x, double y, double z) {
        return of((long) Math.floor(x), (long) Math.floor(y), (long) Math.floor(z));
    }

    /** SplitMix64's finaliser: every bit of the input stirs every bit of the output. */
    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** Degrees about the vertical, 0 to 360. */
    public double yaw() {
        return yaw;
    }

    /** Degrees the disk's face is tipped up toward a level viewer, 0 to 90. */
    public double tilt() {
        return tilt;
    }

    /** 1 or -1: which way it turns. Seen from above, 1 turns clockwise (east to south) and -1 anticlockwise, for a small tilt. */
    public int spin() {
        return spin;
    }

    public double ux() {
        return ux;
    }

    public double uy() {
        return uy;
    }

    public double uz() {
        return uz;
    }

    public double vx() {
        return vx;
    }

    public double vy() {
        return vy;
    }

    public double vz() {
        return vz;
    }

    /** The disk's normal, u x v: along it a viewer sees the disk face-on. */
    public double nx() {
        return uy * vz - uz * vy;
    }

    public double ny() {
        return uz * vx - ux * vz;
    }

    public double nz() {
        return ux * vy - uy * vx;
    }
}
