package com.voidreclaimer.ship.motion;

import net.minecraft.world.phys.Vec3;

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
}
