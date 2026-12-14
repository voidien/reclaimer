package com.voidreclaimer.ship.motion;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * The plain maths of a moving ship, for the ship layer ({@code ship.motion}). Speeds are Sable's: blocks a second and radians a second.
 * Pure, so it is unit tested.
 */
public final class ShipKinematics {
    /**
     * Under this speed, in blocks a second, a ship is left alone by the precision corrector and by Earth's wind, so one lying on
     * ground or held by something comes to rest and Sable puts it to sleep (i119, the owner's choice of 2026-11-12). What it costs: a
     * ship drifting slower than this far from the origin may stall on rounding, and the wind never starts a ship hanging still.
     */
    public static final double HELD_SPEED = 0.02;
    /**
     * And under this spin, in radians a second: a ship that turns in place far out is still corrected, as before (the reviewer's point,
     * 2026-11-12; a landed hull and a deck at a wall turn at about 0.002).
     */
    public static final double HELD_SPIN = 0.02;

    public static final double TICKS_PER_SECOND = 20.0;

    private ShipKinematics() {}

    /** How fast {@code point} on a ship goes: the ship's speed at its centre of mass, plus its turning about it. */
    public static Vec3 pointVelocity(Vec3 linear, Vec3 angular, Vec3 centreOfMass, Vec3 point) {
        return linear.add(angular.cross(point.subtract(centreOfMass)));
    }

    /**
     * Where {@code point}, a place in the world while a ship stood at {@code placeThen} turned by {@code turnThen}, is in the world with the
     * ship at {@code placeNow} turned by {@code turnNow}, keeping its place relative to the ship ({@code ClickRewind}). Holds for any pose
     * that maps a ship's own coordinates as its place plus its turn of a fixed part (its rotation point and scale unchanged between the two).
     */
    public static Vec3 carried(Vec3 point, Vec3 placeThen, Quaterniondc turnThen, Vec3 placeNow, Quaterniondc turnNow) {
        Vector3d offset = new Vector3d(point.x - placeThen.x, point.y - placeThen.y, point.z - placeThen.z);
        turnThen.transformInverse(offset);
        turnNow.transform(offset);
        return new Vec3(placeNow.x + offset.x, placeNow.y + offset.y, placeNow.z + offset.z);
    }

    /**
     * How far to move a guest at {@code guest} so they keep their place to a ship as it was posed at {@code placeThen}, turned by
     * {@code turnThen}, now that it lands at {@code placeNow} turned by {@code turnNow}: their offset from it then, turned by the change of
     * turn about its middle, set at its middle now (carried-frame-turn: the orbit catch-up's armed guest, back at rest while the hull flew
     * and spun on through the wait for their client).
     */
    public static Vec3 keptPlaceBy(Vec3 guest, Vec3 placeThen, Quaterniondc turnThen, Vec3 placeNow, Quaterniondc turnNow) {
        return carried(guest, placeThen, turnThen, placeNow, turnNow).subtract(guest);
    }

    /**
     * Where {@code point} lies in the hull's own coordinates, for a ship whose middle is at {@code middle}, turned by {@code turn}: its
     * offset from the middle, turned back. The orbit catch-up logs an armed guest's place so, as the hull woke and after the carry, to show
     * from a log alone whether the guest kept their place to it ({@link #keptPlaceBy}; catchup-log-hull-place).
     */
    public static Vec3 inHull(Vec3 point, Vec3 middle, Quaterniondc turn) {
        Vector3d offset = new Vector3d(point.x - middle.x, point.y - middle.y, point.z - middle.z);
        turn.transformInverse(offset);
        return new Vec3(offset.x, offset.y, offset.z);
    }

    /** Where {@code local}, a place in the hull's own coordinates ({@link #inHull}), is in the world, the ship's middle at {@code middle} turned by {@code turn}. */
    public static Vec3 atHull(Vec3 local, Vec3 middle, Quaterniondc turn) {
        Vector3d offset = new Vector3d(local.x, local.y, local.z);
        turn.transform(offset);
        return new Vec3(middle.x + offset.x, middle.y + offset.y, middle.z + offset.z);
    }

    /** {@code look}, a direction in the world, in the hull's own frame for a ship turned by {@code turn}: turned back. */
    public static Vec3 lookInHull(Vec3 look, Quaterniondc turn) {
        Vector3d along = new Vector3d(look.x, look.y, look.z);
        turn.transformInverse(along);
        return new Vec3(along.x, along.y, along.z);
    }

    /** {@code local}, a direction in the hull's own frame ({@link #lookInHull}), in the world for a ship turned by {@code turn}. */
    public static Vec3 lookAtHull(Vec3 local, Quaterniondc turn) {
        Vector3d along = new Vector3d(local.x, local.y, local.z);
        turn.transform(along);
        return new Vec3(along.x, along.y, along.z);
    }

    /**
     * The yaw and the pitch, in degrees as a player's ({@code Vec3.directionFromRotation}), that look along {@code look}, which need not be
     * a unit vector; straight up or down keeps {@code yawIfVertical}. Measured with {@code atan2}, which keeps its precision near the poles.
     */
    public static float[] yawPitch(Vec3 look, float yawIfVertical) {
        double flat = Math.sqrt(look.x * look.x + look.z * look.z);
        float pitch = (float) Math.toDegrees(Math.atan2(-look.y, flat));
        float yaw = flat < 1.0E-9 ? yawIfVertical : (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        return new float[] {yaw, pitch};
    }

    /**
     * The smallest step Sable's physics can make at {@code at}, in blocks: it keeps a ship's place in single precision, in the world's
     * coordinates, so the step is that of a float at the largest of them. Measured (`shipPrecisionBench`): about 0.03 blocks 315,000
     * blocks out, and a move smaller than about half of it in a physics step is lost.
     */
    public static double roundingStep(Vec3 at) {
        double far = Math.max(Math.abs(at.x), Math.max(Math.abs(at.y), Math.abs(at.z)));
        return Math.ulp((float) far);
    }

    /** {@code perSecond} as a move in one tick. */
    public static Vec3 perTick(Vec3 perSecond) {
        return perSecond.scale(1.0 / TICKS_PER_SECOND);
    }

    /**
     * The most a block of a ship up to {@code reach} blocks from its centre of mass is pulled, in blocks a second squared, between two
     * samples {@code seconds} apart (block wear PR 9a): what pushed the ship's centre, less what a field gave every block alike
     * ({@code fieldChange}, a black hole's pull, which a ship falls with and does not feel), plus, at that reach, what its turning
     * speeding up or slowing adds and what holds a block on a turning ship ({@code spin^2 reach}). The three are added as if they pointed
     * the same way, so this is the most any block can feel, and exact for a ship that only speeds up or only spins.
     */
    public static double furthestPull(Vec3 linearBefore, Vec3 linearNow, Vec3 angularBefore, Vec3 angularNow, Vec3 fieldChange, double seconds,
            double reach) {
        if (!(seconds > 0.0)) {
            return 0.0;
        }
        double pushed = linearNow.subtract(linearBefore).subtract(fieldChange).length() / seconds;
        double turnChange = angularNow.subtract(angularBefore).length() / seconds;
        return pushed + Math.max(0.0, reach) * (turnChange + angularNow.lengthSqr());
    }
}
