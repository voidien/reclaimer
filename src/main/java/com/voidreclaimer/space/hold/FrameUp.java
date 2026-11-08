package com.voidreclaimer.space.hold;

import net.minecraft.world.phys.Vec3;

/**
 * An up that keeps changing (plan step 3.2): a point field's up is away from its pull, so it turns as a body walks round the field's
 * centre. Which way the body faces is carried across each change of up by the smallest turn that takes the old up to the new, so a
 * body walking straight ahead keeps walking straight ahead round a sphere and faces the way it started after a lap. The view follows
 * a change of up no faster than a capped rate, so a step over a sharp edge turns the camera smoothly. Pure: all vectors are in one
 * frame (the ship's, or the world's), and every result is unit long.
 */
public final class FrameUp {
    private static final double EPSILON = 1.0e-9;

    private FrameUp() {}

    /**
     * {@code forward} carried from {@code oldUp} to {@code newUp}: turned by the smallest turn that takes one up to the other, then laid
     * flat across the new up. Ups half a turn apart have no smallest turn: the turn is then about {@code forward} itself, so a body
     * flipped over keeps facing the same way. A forward along the up is replaced by any direction across the new up.
     */
    public static Vec3 carry(Vec3 oldUp, Vec3 newUp, Vec3 forward) {
        Vec3 from = unit(oldUp);
        Vec3 to = unit(newUp);
        double cos = clamp(from.dot(to));
        Vec3 axis = from.cross(to);
        Vec3 turned;
        if (axis.lengthSqr() > EPSILON) {
            turned = rotate(forward, axis.normalize(), Math.acos(cos));
        } else if (cos > 0) {
            turned = forward;
        } else {
            Vec3 flat = forward.subtract(from.scale(forward.dot(from)));
            turned = rotate(forward, flat.lengthSqr() > EPSILON ? flat.normalize() : across(from), Math.PI);
        }
        return flatten(turned, to);
    }

    /**
     * {@code from} turned toward {@code to} by at most {@code maxRadians}, along the great circle between them: the camera's up eased
     * onto the body's. Half a turn apart, it turns about {@code side} if that lies across {@code from}, otherwise about any axis across
     * it.
     */
    public static Vec3 toward(Vec3 from, Vec3 to, double maxRadians, Vec3 side) {
        Vec3 a = unit(from);
        Vec3 b = unit(to);
        double angle = Math.acos(clamp(a.dot(b)));
        if (angle <= maxRadians) {
            return b;
        }
        Vec3 axis = a.cross(b);
        if (axis.lengthSqr() <= EPSILON) {
            Vec3 flat = side.subtract(a.scale(side.dot(a)));
            axis = flat.lengthSqr() > EPSILON ? flat : across(a);
        }
        return unit(rotate(a, axis.normalize(), maxRadians));
    }

    /** The angle between two directions, in radians. */
    public static double angle(Vec3 a, Vec3 b) {
        return Math.acos(clamp(unit(a).dot(unit(b))));
    }

    /** {@code v} with its part along {@code up} taken out, unit long; any direction across {@code up} if nothing is left. */
    public static Vec3 flatten(Vec3 v, Vec3 up) {
        Vec3 u = unit(up);
        Vec3 flat = v.subtract(u.scale(v.dot(u)));
        return flat.lengthSqr() > EPSILON ? flat.normalize() : across(u);
    }

    /** {@code v} turned by {@code radians} about the unit {@code axis}, right-handed (Rodrigues). */
    static Vec3 rotate(Vec3 v, Vec3 axis, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return v.scale(cos).add(axis.cross(v).scale(sin)).add(axis.scale(axis.dot(v) * (1 - cos)));
    }

    /** A unit direction across the unit {@code up}: the world axis least along it, made square to it. */
    static Vec3 across(Vec3 up) {
        double ax = Math.abs(up.x);
        double ay = Math.abs(up.y);
        double az = Math.abs(up.z);
        Vec3 axis = ax <= ay && ax <= az ? new Vec3(1, 0, 0) : ay <= az ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1);
        return axis.subtract(up.scale(axis.dot(up))).normalize();
    }

    private static Vec3 unit(Vec3 v) {
        double length = v.length();
        if (!(length > EPSILON) || !Double.isFinite(length)) {
            throw new IllegalArgumentException("not a direction: " + v);
        }
        return v.scale(1.0 / length);
    }

    private static double clamp(double cos) {
        return Math.max(-1.0, Math.min(1.0, cos));
    }
}
