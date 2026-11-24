package com.voidreclaimer.ship;

import net.minecraft.world.phys.Vec3;

/**
 * Config-free numbers of a Mag Clamp's pull (`docs/design/ships-and-stations.md`, "Mag Clamp"), so they can be unit-tested. Speeds are
 * in blocks a second, masses in Sable's units: an impulse divided by a ship's mass is the speed it gains.
 */
public final class MagClampPullMath {
    private MagClampPullMath() {}

    /** How fast the clamp's face nears the point it pulls at, along {@code way} (from the face to that point): below zero while they part. */
    public static double closing(Vec3 faceSpeed, Vec3 pointSpeed, Vec3 way) {
        return faceSpeed.subtract(pointSpeed).dot(way);
    }

    /**
     * The impulse one step of {@code seconds} gives each of the two ships, the clamp's toward the other and the other back toward the
     * clamp: it raises the speed they close at by at most {@code pull} blocks a second each second, and never past {@code most}. Each
     * gains it divided by its own mass, so a light ship pulled to a heavy one does nearly all the moving, and nothing is made from
     * nothing. Zero once they close at {@code most} or faster, or for a number that is none.
     */
    public static double impulse(double clampShipMass, double otherMass, double closing, double most, double pull, double seconds) {
        double shared = shared(clampShipMass, otherMass);
        double wanting = most - closing;
        if (!(shared > 0.0) || !(wanting > 0.0) || !(pull > 0.0) || !(seconds > 0.0) || !Double.isFinite(shared)) {
            return 0.0;
        }
        return shared * Math.min(wanting, pull * seconds);
    }

    /**
     * The mass that counts between the two: {@link ShipPushMath#shared}, and for a ship held still (a Station Anchor's, given as an
     * endless mass) the other's whole mass, since all the closing is the free one's. Two held still share none.
     */
    public static double shared(double one, double other) {
        boolean oneHeld = one == Double.POSITIVE_INFINITY;
        boolean otherHeld = other == Double.POSITIVE_INFINITY;
        if (oneHeld && otherHeld) {
            return 0.0;
        }
        if (oneHeld || otherHeld) {
            double free = oneHeld ? other : one;
            return free > 0.0 ? free : 0.0;
        }
        return ShipPushMath.shared(one, other);
    }

    /**
     * What a Helm's dampener should hold of {@code drift} (in the ship's frame) while Mag Clamps pull the ship along {@code ways} (unit
     * directions toward what pulls it, in the same frame): all of it but the closing along each way, up to {@code most}. So the dampener
     * still takes off drift to the side, and anything past the clamp's closing speed, and a ship drifting away is still braked.
     */
    public static org.joml.Vector3d leaveOut(org.joml.Vector3d drift, java.util.List<org.joml.Vector3d> ways, double most) {
        org.joml.Vector3d left = new org.joml.Vector3d(drift);
        for (org.joml.Vector3d way : ways) {
            double along = left.dot(way);
            if (along > 0.0 && Double.isFinite(along)) {
                left.fma(-Math.min(along, Math.max(0.0, most)), way);
            }
        }
        return left;
    }

    /**
     * What a pull has gained, to know when it has gone nowhere (held by something stronger, or against rock between the ships): the
     * ships' distance as it stood at the last look that gained ground, and the looks since. Read by distance and not by closing speed,
     * because the pull's own push on a ship held still reads as a closing speed of a few hundredths of a block a second.
     */
    public record Progress(double kept, int still) {
        /** Nothing seen yet: the next look starts it. */
        public static final Progress NONE = new Progress(Double.NaN, 0);

        /**
         * After a look at {@code distance}: a distance that has fallen {@code gain} blocks or more from the one kept is ground gained
         * (it becomes the one kept, and the looks since start again); any other look, a distance that held, rose or fell less, counts
         * one more. A distance that is none (not a number) starts again.
         */
        public Progress look(double distance, double gain) {
            if (!Double.isFinite(distance)) {
                return NONE;
            }
            if (!Double.isFinite(kept) || kept - distance >= gain) {
                return new Progress(distance, 0);
            }
            return new Progress(kept, still + 1);
        }

        /** Whether {@code looks} or more in a row gained no ground. */
        public boolean stalled(int looks) {
            return still >= looks;
        }
    }
}
