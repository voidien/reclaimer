package com.voidreclaimer.space.hold;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Looking around in a ship's frame (held bodies, plan step 2.2). A held body keeps its own yaw and pitch about the frame's up, and the
 * mouse turns those; its world yaw and pitch are worked out from the turned look, so vanilla's raycasts still go where it looks. Vanilla
 * clamps world pitch at straight up and down, which on a wall would stop the view at the world's vertical: the local angles never meet
 * that limit, only their own floor's. Pure, so the angles can be unit-tested; the turn into the world is the caller's. Angles are
 * measured with {@code atan2}, not {@code acos}: vanilla's view vector is not quite unit length.
 */
public final class FrameLook {
    /** A look closer than this to along up (or the world's vertical) has no yaw of its own: the last one is kept. */
    static final double ALONG_UP = 1.0e-6;

    private FrameLook() {}

    /** Yaw and pitch in Minecraft's sense, in degrees: yaw turns about up, pitch is positive looking down and stays within ±90. */
    public record Angles(float yaw, float pitch) {}

    /** The way a yaw of 0 faces, in the ship's coordinates: south (+Z) on a floor or a ceiling, as vanilla's 0, and +Y on a wall. */
    public static Vec3 reference(Direction up) {
        return up.getAxis() == Direction.Axis.Y ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
    }

    /**
     * The three ways a look's angles are measured by, unit vectors in the ship's coordinates: {@code up}, the way a yaw of 0 faces
     * ({@code forward}) and the left of that.
     */
    public record Basis(Vec3 left, Vec3 up, Vec3 forward) {}

    /** The basis of a body standing on {@code face}'s own axis: its up the face's, its yaw 0 {@link #reference}. */
    public static Basis basis(Direction face) {
        Vec3 u = unit(face);
        Vec3 forward = reference(face);
        return new Basis(u.cross(forward), u, forward);
    }

    /**
     * The basis of a body held on {@code face} whose up is {@code up} exactly, a unit vector (plan step 3.2d): the face's own basis,
     * turned by the least turn that takes the face's axis to that up. On the axis it is the face's own, bit for bit.
     */
    public static Basis basis(Direction face, Vec3 up) {
        Basis flat = basis(face);
        if (TurnedSweep.onAxis(up, face)) {
            return flat;
        }
        org.joml.Quaterniond lean = new org.joml.Quaterniond().rotationTo(flat.up().x, flat.up().y, flat.up().z, up.x, up.y, up.z);
        return new Basis(turned(lean, flat.left()), up, turned(lean, flat.forward()));
    }

    /**
     * {@code look}, measured in {@code from}, as it is measured in {@code to} once the body's up has gone from the one to the other
     * (plan step 3.2e): the look itself is turned by the least turn between the two ups, so a body walking round a ball keeps looking
     * the way it walks, and a lap brings its yaw back. The yaw is the one nearest the old.
     */
    public static Angles carry(Basis from, Basis to, Angles look) {
        Vec3 a = from.up();
        Vec3 b = to.up();
        org.joml.Quaterniond turn = new org.joml.Quaterniond().rotationTo(a.x, a.y, a.z, b.x, b.y, b.z);
        return fromLook(to, turned(turn, look(from, look.yaw(), look.pitch())), look.yaw());
    }

    /**
     * The up between {@code oldUp}, a tick ago, and {@code up}, now, {@code partial} of the way along the least turn from the one to the
     * other (plan step 3.2e): what a frame between two ticks is drawn by, so a body walking round a ball tips smoothly, not 20 times a
     * second. {@code up} itself where there is no old one or the tick is over.
     */
    public static Vec3 between(@javax.annotation.Nullable Vec3 oldUp, Vec3 up, float partial) {
        if (oldUp == null || partial >= 1.0f || oldUp.equals(up)) {
            return up;
        }
        return FrameUp.toward(oldUp, up, FrameUp.angle(oldUp, up) * Math.max(0.0f, partial), FrameUp.across(oldUp));
    }

    private static Vec3 turned(org.joml.Quaterniond by, Vec3 v) {
        org.joml.Vector3d out = by.transform(new org.joml.Vector3d(v.x, v.y, v.z));
        return new Vec3(out.x, out.y, out.z);
    }

    /** The look along {@code yaw} and {@code pitch} about {@code up}, a unit vector in the ship's coordinates. With up +Y it is vanilla's. */
    public static Vec3 look(Direction up, float yaw, float pitch) {
        return look(basis(up), yaw, pitch);
    }

    /** {@link #look(Direction, float, float)} in any basis. */
    public static Vec3 look(Basis basis, float yaw, float pitch) {
        Vec3 u = basis.up();
        Vec3 forward = basis.forward();
        Vec3 left = basis.left();
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        double across = Math.cos(p);
        return forward.scale(Math.cos(y) * across).subtract(left.scale(Math.sin(y) * across)).subtract(u.scale(Math.sin(p)));
    }

    /**
     * The top of a view along {@code yaw} and {@code pitch} in {@code basis}: square to {@link #look}, the basis's up at a level look, and
     * straight up or down the way the yaw faces, so a camera rolled to it still turns with the mouse there, where the up itself lies
     * along the line of sight and says nothing.
     */
    public static Vec3 viewUp(Basis basis, float yaw, float pitch) {
        return look(basis, yaw, pitch - 90f);
    }

    /**
     * The yaw and pitch about {@code up} that look along {@code look} (ship coordinates, any length but zero). The yaw is the one nearest
     * {@code lastYaw}, never wrapped, so a turn interpolates the short way; looking along up it is {@code lastYaw}.
     */
    public static Angles fromLook(Direction up, Vec3 look, float lastYaw) {
        return fromLook(basis(up), look, lastYaw);
    }

    /** {@link #fromLook(Direction, Vec3, float)} in any basis. */
    public static Angles fromLook(Basis basis, Vec3 look, float lastYaw) {
        Vec3 u = basis.up();
        Vec3 forward = basis.forward();
        Vec3 left = basis.left();
        Vec3 n = look.normalize();
        float pitch = (float) -Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, n.dot(u)))));
        double alongForward = n.dot(forward);
        double alongLeft = n.dot(left);
        if (Math.hypot(alongForward, alongLeft) < ALONG_UP) {
            return new Angles(lastYaw, pitch);
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-alongLeft, alongForward));
        return new Angles(lastYaw + wrap(yaw - lastYaw), pitch);
    }

    /** Vanilla's yaw and pitch for a look in the world, the yaw nearest {@code lastYaw}: what a held body's own rotation is set to. */
    public static Angles world(Vec3 worldLook, float lastYaw) {
        return fromLook(Direction.UP, worldLook, lastYaw);
    }

    /** The angles turned by the mouse, in degrees, as vanilla's {@code Entity.turn} turns its own: pitch stops at ±90 about up. */
    public static Angles turn(Angles angles, double yaw, double pitch) {
        return new Angles((float) (angles.yaw() + yaw), (float) Math.max(-90.0, Math.min(90.0, angles.pitch() + pitch)));
    }

    /**
     * How far a camera vanilla puts {@code eyeHeight} above the feet along the world's +Y moves for the eyes to be that far along
     * {@code worldUp} (a unit vector in the world): the up of the frame a held body stands in (plan step 2.3).
     */
    public static Vec3 eyeShift(Vec3 worldUp, double eyeHeight) {
        return worldUp.subtract(0.0, 1.0, 0.0).scale(eyeHeight);
    }

    private static Vec3 unit(Direction up) {
        return new Vec3(up.getStepX(), up.getStepY(), up.getStepZ());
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
