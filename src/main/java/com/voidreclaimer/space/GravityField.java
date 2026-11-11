package com.voidreclaimer.space;

import net.minecraft.world.phys.Vec3;

/**
 * A Gravity Generator's field, as pure math so it can be unit tested. The field is a sphere around the generator; inside it gravity pulls
 * toward the generator ({@link GravityMode#POINT}) or flat onto the surface it is fixed to ({@link GravityMode#PLANE}). Every number is in
 * world units, so a caller on a ship turns the generator's place and facing into the world first. Pulls are in blocks per tick squared.
 */
public final class GravityField {
    /** Vanilla's gravity for a living entity, in blocks per tick squared: what a strength of 1 means. */
    public static final double NORMAL = 0.08;
    /** Closer than this to a point field's middle nothing pulls, so nothing sits on the generator and shakes. */
    public static final double CENTRE = 0.5;
    /** A plane field pulls on its own side of the surface, and this far behind it, so what lies on that surface counts. */
    public static final double BEHIND = 0.25;
    /** The radii a sneak-click steps through; a computer can set any whole number up to the configured largest. */
    public static final int[] RADII = {4, 8, 16, 24, 32, 48, 64, 96, 128};

    private GravityField() {}

    /** A radius a generator may have: whole blocks from 1 to {@code max}. */
    public static int radius(int asked, int max) {
        return Math.max(1, Math.min(Math.max(1, max), asked));
    }

    /**
     * A strength a generator may have, as a share of normal gravity, from -1 to 1. A negative field pushes: away from the face it
     * stands on in plane mode, away from its middle in point mode (held bodies plan, Track G1).
     */
    public static double strength(double asked) {
        return Double.isNaN(asked) ? 0.0 : Math.max(-1.0, Math.min(1.0, asked));
    }

    /** A strength a field that only pulls may have (a rock's own field), from 0 to 1. */
    public static double pullOnly(double asked) {
        return Math.max(0.0, strength(asked));
    }

    /** The radius after {@code current} on a sneak-click: the next step up to {@code max}, then the smallest again. */
    public static int nextRadius(int current, int max) {
        int top = Math.max(1, max);
        for (int step : RADII) {
            if (step > current && step <= top) {
                return step;
            }
        }
        if (current < top) {
            return top;
        }
        return Math.min(RADII[0], top);
    }

    /** Forge Energy a tick for a field this size: a base, and more with the area of the sphere and how strong it is, pulling or pushing. */
    public static int fePerTick(int radius, double strength, int base, double perRadiusSquared) {
        return Math.max(0, base) + (int) Math.ceil(Math.max(0.0, perRadiusSquared) * radius * (double) radius * Math.abs(strength(strength)));
    }

    /**
     * The pull at {@code at} from one field, or zero outside it. A negative strength turns it round: a push, in the same places.
     *
     * @param centre the middle of the generator block, in the world
     * @param up     a unit vector out of the face the generator stands on, in the world: away from the surface it is fixed to
     */
    public static Vec3 pull(GravityMode mode, Vec3 centre, Vec3 up, double radius, double strength, Vec3 at) {
        double s = strength(strength);
        if (s == 0.0 || radius <= 0.0 || at.distanceToSqr(centre) > radius * radius) {
            return Vec3.ZERO;
        }
        if (mode == GravityMode.POINT) {
            Vec3 toward = centre.subtract(at);
            double distance = toward.length();
            return distance < CENTRE ? Vec3.ZERO : toward.scale(NORMAL * s / distance);
        }
        Vec3 surface = centre.subtract(up.scale(0.5));
        return at.subtract(surface).dot(up) < -BEHIND ? Vec3.ZERO : up.scale(-NORMAL * s);
    }

    /**
     * A box field's sides in the world (Track G2): {@code width} along {@code across} and {@code depth} along {@code along}, both
     * centred on the generator, and {@code height} out of the face it stands on. The three axes are unit vectors at right angles,
     * the third being the field's up.
     */
    public record Box(Vec3 across, Vec3 along, double width, double height, double depth) {}

    /**
     * The two axes a box field's width and depth lie along for a generator facing {@code facing}, in its own block coordinates:
     * x and z for one on a floor or a ceiling, z and y on an east or west wall, x and y on a north or south wall.
     */
    public static Vec3[] boxAxes(net.minecraft.core.Direction facing) {
        return switch (facing.getAxis()) {
            case Y -> new Vec3[] {new Vec3(1, 0, 0), new Vec3(0, 0, 1)};
            case X -> new Vec3[] {new Vec3(0, 0, 1), new Vec3(0, 1, 0)};
            case Z -> new Vec3[] {new Vec3(1, 0, 0), new Vec3(0, 1, 0)};
        };
    }

    /** Whether {@code at} is inside a box field: over its surface up to its height (and {@link #BEHIND} under it), within its sides. */
    public static boolean inBox(Vec3 centre, Vec3 up, Box box, Vec3 at) {
        Vec3 from = at.subtract(centre.subtract(up.scale(0.5)));
        double over = from.dot(up);
        return over >= -BEHIND && over <= box.height() && Math.abs(from.dot(box.across())) <= box.width() / 2.0
                && Math.abs(from.dot(box.along())) <= box.depth() / 2.0;
    }

    /** The pull at {@code at} from a box field: flat onto its face inside the box (a push for a negative strength), zero outside it. */
    public static Vec3 pullBox(Vec3 centre, Vec3 up, Box box, double strength, Vec3 at) {
        double s = strength(strength);
        return s == 0.0 || !inBox(centre, up, box, at) ? Vec3.ZERO : up.scale(-NORMAL * s);
    }

    /** How far from the generator's middle a box field reaches at most: the radius of the sphere that holds the whole box. */
    public static double boxReach(double width, double height, double depth) {
        double out = Math.max(height - 0.5, 0.5 + BEHIND);
        return Math.sqrt(width * width / 4.0 + depth * depth / 4.0 + out * out);
    }

    /**
     * Forge Energy a tick for a box field: a base, and more with its volume and how strong it is (the owner's answer of 2026-11-10: by
     * volume, so a tall box costs more). A cube as wide as a sphere's diameter costs what that sphere does, and a box of any shape what
     * the cube of its volume does: the volume to the power two thirds, over four, stands where the sphere's radius squared does.
     */
    public static int fePerTickBox(int width, int height, int depth, double strength, int base, double perRadiusSquared) {
        double volume = Math.max(0, width) * (double) Math.max(0, height) * Math.max(0, depth);
        return Math.max(0, base) + (int) Math.ceil(Math.max(0.0, perRadiusSquared) * Math.pow(volume, 2.0 / 3.0) / 4.0 * Math.abs(strength(strength)) - 1.0E-9);
    }

    /**
     * A pull as a share of normal gravity, to two places, for a readout ("0.2", "1", "0.05"): null for a pull too weak to show, so a
     * readout says nothing where nothing can be felt.
     */
    @javax.annotation.Nullable
    public static String shown(Vec3 pull) {
        long hundredths = Math.round(pull.length() / NORMAL * 100.0);
        if (hundredths <= 0) {
            return null;
        }
        String whole = Long.toString(hundredths / 100);
        long rest = hundredths % 100;
        return rest == 0 ? whole : rest % 10 == 0 ? whole + "." + rest / 10 : whole + "." + (rest < 10 ? "0" : "") + rest;
    }

    /** Pulls from overlapping fields add up, to no more than normal gravity. */
    public static Vec3 add(Vec3 total, Vec3 pull) {
        Vec3 sum = total.add(pull);
        double length = sum.length();
        return length > NORMAL ? sum.scale(NORMAL / length) : sum;
    }

    /**
     * Whether a pull is near enough to world-down that bodies and mobs can stand and walk under it, as on a planet: within
     * {@code maxDegrees} of straight down. Standing is always world-upright on Sable, so any other pull holds them to a surface instead.
     */
    public static boolean upright(Vec3 pull, double maxDegrees) {
        double length = pull.length();
        if (length <= 1.0E-9 || pull.y >= 0.0) {
            return false;
        }
        return -pull.y / length >= Math.cos(Math.toRadians(maxDegrees)) - 1.0E-9;
    }
}
