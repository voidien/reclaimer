package com.voidreclaimer.ship;

import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The maths of a Helm matching speed with another vessel (Space Engineers' relative dampeners): the dampener then stops the vessel's
 * drift relative to that vessel, not to the world, so the two fly together. Pure, for unit tests.
 */
public final class SpeedMatch {
    private SpeedMatch() {}

    /** The gap between two boxes, in blocks: nothing where they touch or overlap. */
    public static double gap(BoundingBox3dc a, BoundingBox3dc b) {
        return gap(a.minX(), a.maxX(), b.minX(), b.maxX(), a.minY(), a.maxY(), b.minY(), b.maxY(), a.minZ(), a.maxZ(), b.minZ(), b.maxZ());
    }

    static double gap(double aMinX, double aMaxX, double bMinX, double bMaxX, double aMinY, double aMaxY, double bMinY, double bMaxY,
                      double aMinZ, double aMaxZ, double bMinZ, double bMaxZ) {
        double x = apart(aMinX, aMaxX, bMinX, bMaxX), y = apart(aMinY, aMaxY, bMinY, bMaxY), z = apart(aMinZ, aMaxZ, bMinZ, bMaxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static double apart(double aMin, double aMax, double bMin, double bMax) {
        return Math.max(0.0, Math.max(bMin - aMax, aMin - bMax));
    }

    /** How far past the range it was picked in a matched vessel may get before the match is dropped: no flicker at the edge. */
    public static final double KEEP = 1.5;

    /** Whether a vessel {@code gap} blocks away can be picked ({@code held} false) or kept ({@code held} true) with {@code range}. */
    public static boolean inRange(double gap, double range, boolean held) {
        return range > 0.0 && gap <= (held ? range * KEEP : range);
    }

    /** The drift the dampener works against: the vessel's own speed less the matched vessel's, both in the world. */
    public static Vector3d drift(Vector3dc speed, Vector3dc matched) {
        return new Vector3d(speed).sub(matched);
    }
}
