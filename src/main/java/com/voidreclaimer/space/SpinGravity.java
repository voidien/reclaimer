package com.voidreclaimer.space;

import net.minecraft.world.phys.Vec3;

/**
 * Spin gravity (held bodies plan, Phase 5): what a spinning ship does to the things aboard it. Pure maths, no game state.
 *
 * <p>A thing riding a ship that turns at {@code w} radians a second, {@code r} blocks from its axis, is thrown outward at
 * {@code w * w * r}: straight out from the axis, more the further out it is, nothing on the axis itself. There is no Coriolis push;
 * the plan leaves it out so walking a ring feels like walking a floor.
 */
public final class SpinGravity {
    private static final double TICKS_PER_SECOND = 20.0;

    private SpinGravity() {}

    /**
     * How a ship turned between two of its orientations {@code ticks} game ticks apart, in the world: radians a second along the axis,
     * the short way round. For a side that has no word of the ship's turning and reads it from its poses (a client). Zero for no time
     * between them or an orientation that is no number.
     */
    public static Vec3 spin(org.joml.Quaterniondc then, org.joml.Quaterniondc now, double ticks) {
        if (!(ticks > 0.0)) {
            return Vec3.ZERO;
        }
        // now = turn * then, so the turn in the world is now * then^-1.
        org.joml.Quaterniond turn = new org.joml.Quaterniond(now).mul(new org.joml.Quaterniond(then).conjugate()).normalize();
        if (turn.w < 0.0) {
            turn.set(-turn.x, -turn.y, -turn.z, -turn.w);
        }
        double sine = Math.sqrt(turn.x * turn.x + turn.y * turn.y + turn.z * turn.z);
        if (!(sine > 1.0E-12)) {
            return Vec3.ZERO;
        }
        double rate = 2.0 * Math.atan2(sine, turn.w) / (ticks / TICKS_PER_SECOND);
        return new Vec3(turn.x / sine * rate, turn.y / sine * rate, turn.z / sine * rate);
    }

    /**
     * The outward pull at {@code at}, in blocks per tick squared, never more than normal gravity ({@link GravityField#NORMAL}).
     *
     * @param spin      the ship's turning in the world, radians a second, along its axis
     * @param centre    a point on the axis in the world: the ship's centre of mass
     * @param threshold the slowest turning that pulls at all, radians a second; at or under it the pull is zero
     */
    public static Vec3 pull(Vec3 spin, Vec3 centre, Vec3 at, double threshold) {
        double rate = spin.length();
        // NaN fails the comparison.
        if (!(rate > Math.max(0.0, threshold))) {
            return Vec3.ZERO;
        }
        Vec3 axis = spin.scale(1.0 / rate);
        Vec3 arm = at.subtract(centre);
        Vec3 out = arm.subtract(axis.scale(arm.dot(axis)));
        Vec3 pull = out.scale(rate * rate / (TICKS_PER_SECOND * TICKS_PER_SECOND));
        double length = pull.length();
        if (!(length > 0.0) || Double.isInfinite(length)) {
            return Vec3.ZERO;
        }
        return length > GravityField.NORMAL ? pull.scale(GravityField.NORMAL / length) : pull;
    }
}
