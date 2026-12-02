package com.voidreclaimer.flight;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * A flying body's whole turn, Space Engineers style (held bodies, plan step 2.10): Minecraft's yaw and pitch for where it looks, and a roll
 * about that look, in degrees. Vanilla keeps only yaw and pitch and stops pitch at straight up and down, so in flight the mouse and Q/E turn
 * this instead: with the view rolled, the mouse turns the way the screen shows. {@link #turn} turns about the body's own axes and goes
 * over the top; {@link #turnLevel} keeps vanilla's turn about the world's up. The player's own yaw and pitch are set from it, so vanilla's raycasts still go where it looks. Pure, so the turns can
 * be unit tested.
 *
 * @param yaw   vanilla's yaw: 0 looks south (+Z), 90 west; never wrapped, so a turn interpolates the short way
 * @param pitch vanilla's pitch: positive looks down, within ±90
 * @param roll  about the look, positive rolling right (clockwise as the body sees it), within [-180, 180)
 */
public record FlightAttitude(float yaw, float pitch, float roll) {
    /** A look closer than this to straight up or down has no yaw of its own: the last one is kept and the roll takes the rest. */
    static final double ALONG_VERTICAL = 1.0e-6;

    /** The body's axes in the world, unit vectors at right angles: where it looks, its up (the top of the screen) and its right. */
    public record Basis(Vec3 forward, Vec3 up, Vec3 right) {
        /** Each part of {@code thrust}, an input's axes, along this basis: what {@link FlightPhysics#thrustDirection} gives unrolled. */
        public Vec3 along(double forwardAxis, double strafeAxis, double verticalAxis) {
            return forward.scale(forwardAxis).add(right.scale(strafeAxis)).add(up.scale(verticalAxis));
        }
    }

    /** Vanilla's look at {@code yaw} and {@code pitch} with no roll. */
    public static FlightAttitude level(float yaw, float pitch) {
        return new FlightAttitude(yaw, pitch, 0f);
    }

    /** This turn's axes in the world. With no roll, they are vanilla's view, its up and its right ({@link FlightPhysics#thrustDirection}). */
    public Basis basis() {
        Vec3 forward = view(pitch, yaw);
        Vec3 up = view(pitch - 90.0, yaw);
        Vec3 right = forward.cross(up);
        double r = Math.toRadians(roll);
        double c = Math.cos(r);
        double s = Math.sin(r);
        return new Basis(forward, up.scale(c).add(right.scale(s)), right.scale(c).subtract(up.scale(s)));
    }

    /**
     * Turned by the mouse, in degrees, about the body's own axes: {@code yaw} about its up (positive to the right, as vanilla's), then
     * {@code pitch} about its right (positive down). Nothing stops it at straight up or down.
     */
    public FlightAttitude turn(double yaw, double pitch) {
        Basis b = basis();
        double y = Math.toRadians(yaw);
        Vec3 forward = b.forward.scale(Math.cos(y)).add(b.right.scale(Math.sin(y)));
        Vec3 right = b.right.scale(Math.cos(y)).subtract(b.forward.scale(Math.sin(y)));
        double p = Math.toRadians(pitch);
        Vec3 up = b.up.scale(Math.cos(p)).add(forward.scale(Math.sin(p)));
        forward = forward.scale(Math.cos(p)).subtract(b.up.scale(Math.sin(p)));
        return of(new Basis(forward, up, right), this.yaw);
    }

    /**
     * Turned by the mouse, in degrees, the way the rolled screen shows, but about the world's up as vanilla's turn is: the mouse's
     * movement is turned by the roll into vanilla's yaw and pitch, and pitch stops at ±90. With no roll it is vanilla's turn exactly, and
     * the roll never changes, so the view never drifts off level by itself, but at a steep pitch the view no longer goes the way the mouse
     * does, and pitch stops at straight up and down. Client config {@code camera.freeFlightTurn} off ({@link #mouseTurn}).
     */
    public FlightAttitude turnLevel(double yaw, double pitch) {
        double r = Math.toRadians(roll);
        double c = Math.cos(r);
        double s = Math.sin(r);
        double turnYaw = yaw * c - pitch * s;
        double turnPitch = yaw * s + pitch * c;
        return new FlightAttitude((float) (this.yaw + turnYaw), (float) Math.max(-90.0, Math.min(90.0, this.pitch + turnPitch)), roll);
    }

    /**
     * The mouse's turn in flight: the free one ({@link #turn}), Space Engineers' way, so the view always goes the way the mouse does on
     * the rolled screen (the owner's answer of 2026-11-09), or with {@code free} off the level one ({@link #turnLevel}).
     */
    public FlightAttitude mouseTurn(boolean free, double yaw, double pitch) {
        return free ? turn(yaw, pitch) : turnLevel(yaw, pitch);
    }

    /** Rolled by {@code degrees} about the look, positive to the right. The look itself doesn't move. */
    public FlightAttitude roll(double degrees) {
        return new FlightAttitude(yaw, pitch, wrap(roll + (float) degrees));
    }

    /**
     * This turn turned in the world by {@code rotation}: its look, up and right turned with it and read back, with the yaw nearest this
     * one ({@link #of}), so where it looks in a frame turned by {@code rotation} stays the same. The roll is the turn's about the new look,
     * and looking straight down or up the yaw is kept and the whole turn goes into the roll: right for a flying body, whose roll its client
     * keeps. Vanilla's view has none: {@link #levelTurnedBy}.
     */
    public FlightAttitude turnedBy(Quaterniondc rotation) {
        Basis b = basis();
        return of(new Basis(turned(rotation, b.forward), turned(rotation, b.up), turned(rotation, b.right)), yaw);
    }

    /**
     * Vanilla's view, which has no roll, turned in the world by {@code rotation}: the yaw and pitch of {@link #turnedBy}, its roll dropped.
     * A ship's crew is carried so when its hull is turned under it (the Atmospheric Portal's crossing, {@code earth/ShipPortalTravel}), so
     * it still looks at what it looked at aboard. A look turned straight down or up has no yaw of its own: {@link #of} keeps the old one
     * and puts the turn into the roll, so dropping the roll would lose the turn about the vertical (a crew member looking at its feet came
     * out of a level ship's crossing turned the old way, review of tilted-crew-view). There the yaw comes from the turned top of the screen
     * instead: looking down it points the way the body faces, looking up the other way; the yaw nearest this one, never wrapped.
     */
    public FlightAttitude levelTurnedBy(Quaterniondc rotation) {
        Basis b = basis();
        Vec3 forward = turned(rotation, b.forward);
        Vec3 up = turned(rotation, b.up);
        FlightAttitude turned = of(new Basis(forward, up, turned(rotation, b.right)), yaw);
        if (Math.hypot(forward.x, forward.z) >= ALONG_VERTICAL) {
            return level(turned.yaw, turned.pitch);
        }
        Vec3 facing = forward.y < 0 ? up : up.scale(-1.0);
        return level(yaw + wrap((float) Math.toDegrees(Math.atan2(-facing.x, facing.z)) - yaw), turned.pitch);
    }

    private static Vec3 turned(Quaterniondc rotation, Vec3 direction) {
        Vector3d t = rotation.transform(new Vector3d(direction.x, direction.y, direction.z));
        return new Vec3(t.x, t.y, t.z);
    }

    /**
     * The turn whose axes are {@code basis}'s forward and up (the right is worked out from them), with the yaw nearest {@code lastYaw}.
     * Pitched over the top, the look comes back within ±90 with the yaw and roll turned half round: the same axes.
     */
    public static FlightAttitude of(Basis basis, float lastYaw) {
        Vec3 forward = basis.forward.normalize();
        float pitch = (float) -Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, forward.y))));
        float yaw = lastYaw;
        if (Math.hypot(forward.x, forward.z) >= ALONG_VERTICAL) {
            yaw = lastYaw + wrap((float) Math.toDegrees(Math.atan2(-forward.x, forward.z)) - lastYaw);
        }
        Basis flat = level(yaw, pitch).basis();
        Vec3 up = basis.up;
        float roll = (float) Math.toDegrees(Math.atan2(up.dot(flat.right), up.dot(flat.up)));
        return new FlightAttitude(yaw, pitch, wrap(roll));
    }

    /**
     * The roll about the look at {@code yaw} and {@code pitch} that brings the body's up nearest {@code up}, a direction in the world: so a
     * body taking off from a wall keeps the wall's up as its own (held bodies, plan step 2.11). {@code fallback} when {@code up} lies along
     * the look, where every roll is as near.
     */
    public static float rollToward(float yaw, float pitch, Vec3 up, float fallback) {
        Basis flat = level(yaw, pitch).basis();
        double toRight = up.dot(flat.right);
        double toUp = up.dot(flat.up);
        if (toRight * toRight + toUp * toUp < ALONG_VERTICAL * ALONG_VERTICAL) {
            return fallback;
        }
        return wrap((float) Math.toDegrees(Math.atan2(toRight, toUp)));
    }

    /** Between {@code from} and {@code to}, {@code share} of the way: for a camera drawn between ticks. Small turns only, as a tick's are. */
    public static Basis between(Basis from, Basis to, double share) {
        Vec3 forward = lerp(from.forward, to.forward, share).normalize();
        Vec3 up = lerp(from.up, to.up, share);
        up = up.subtract(forward.scale(up.dot(forward))).normalize();
        return new Basis(forward, up, forward.cross(up));
    }

    private static Vec3 lerp(Vec3 from, Vec3 to, double share) {
        return from.add(to.subtract(from).scale(share));
    }

    /** Vanilla's {@code Entity.calculateViewVector} in doubles: yaw 0 looks toward +Z, positive pitch looks down. */
    private static Vec3 view(double pitch, double yaw) {
        double p = Math.toRadians(pitch);
        double y = Math.toRadians(-yaw);
        return new Vec3(Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    /** {@code degrees} brought within [-180, 180). */
    static float wrap(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) {
            wrapped -= 360.0f;
        }
        if (wrapped < -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }
}
