package com.voidreclaimer.debug;

import com.voidreclaimer.body.BodyHeading;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * The words of {@code /vrclient orientation} (the owner's ideas IDEA-001/003/004, row n1207a-physics-tools): one pose of the local
 * player as the last frame had it, the view's angles, the body's heading as angles and a quaternion with its forward and up, the frame
 * holding it (or none), its velocity, and the camera's quaternion with its forward and up, so a turned or rolled view can be read in
 * numbers rather than guessed from pixels. Pure, so the formatting is unit tested; the client gathers the pose
 * ({@code client/debug/OrientationProbe}). Read only.
 */
public final class OrientationReadout {
    /** Blocks a tick to blocks a second. */
    private static final double TICKS_A_SECOND = 20.0;

    private OrientationReadout() {}

    /**
     * The frame a held body stands in: its ship's short id (or the world's own frame), the face it stands on, its exact up in that frame,
     * its up in the world by the frame's pose this tick (null when the ship isn't here), and its speed in the frame, blocks a tick.
     */
    public record Frame(String name, String face, Vec3 exactUp, @Nullable Vec3 worldUp, Vec3 velocity) {}

    /**
     * One pose: the view's yaw, pitch and roll in degrees; the body's heading and whether it turns on its own now (a big body trailing the
     * view) rather than being the view; the holding frame or null; the velocity in the world, blocks a tick; the camera's rotation, its
     * forward and up, and whether it stands off the body (third person, photo mode).
     */
    public record Pose(float viewYaw, float viewPitch, float viewRoll, BodyHeading body, boolean bodyTurning, @Nullable Frame frame,
            Vec3 velocity, Quaterniondc camera, Vec3 cameraForward, Vec3 cameraUp, boolean cameraDetached) {}

    /** The readout's lines: a heading, then view, body, frame, velocity and camera. */
    public static List<String> lines(Pose pose) {
        List<String> lines = new ArrayList<>();
        lines.add("Orientation, as the last frame had it (read only):");
        lines.add("view: yaw " + deg(pose.viewYaw()) + ", pitch " + deg(pose.viewPitch()) + ", roll " + deg(pose.viewRoll()));
        BodyHeading body = pose.body();
        Quaterniond turn = body.rotation();
        Vec3 forward = turned(turn, 0, 0, -1);
        Vec3 up = turned(turn, 0, 1, 0);
        lines.add("body: yaw " + deg(body.yaw()) + ", pitch " + deg(body.pitch()) + ", roll " + deg(body.roll())
                + (pose.bodyTurning() ? " (turning after the view)" : " (the view's)"));
        lines.add("body turn " + quat(turn) + ", forward " + vec(forward) + ", up " + vec(up));
        Frame frame = pose.frame();
        if (frame == null) {
            lines.add("frame: none (not held)");
        } else {
            String world = frame.worldUp() == null ? "its ship isn't here" : vec(frame.worldUp()) + ", body up off it " + deg(angle(up, frame.worldUp()));
            lines.add("frame: " + frame.name() + ", on its " + frame.face() + " face, exact up " + vec(frame.exactUp()) + " in the frame; up in the world " + world);
            lines.add("frame velocity " + vec(frame.velocity()) + " b/t, " + speed(frame.velocity()));
        }
        lines.add("velocity " + vec(pose.velocity()) + " b/t, " + speed(pose.velocity()));
        lines.add("camera " + quat(pose.camera()) + (pose.cameraDetached() ? " (off the body)" : " (at the eyes)"));
        lines.add("camera forward " + vec(pose.cameraForward()) + ", up " + vec(pose.cameraUp()) + "; off the body's forward "
                + deg(angle(forward, pose.cameraForward())) + ", off its up " + deg(angle(up, pose.cameraUp())));
        return lines;
    }

    private static Vec3 turned(Quaterniondc turn, double x, double y, double z) {
        Vector3d v = turn.transform(new Vector3d(x, y, z));
        return new Vec3(v.x, v.y, v.z);
    }

    /** The angle between two directions in degrees, by atan2 (steady near 0 and 180, where acos is not); 0 for a zero vector. */
    static double angle(Vec3 a, Vec3 b) {
        double cross = a.cross(b).length();
        double dot = a.dot(b);
        return cross == 0 && dot == 0 ? 0 : Math.toDegrees(Math.atan2(cross, dot));
    }

    private static String deg(double degrees) {
        return String.format(Locale.ROOT, "%.1f°", clean(degrees, 0.05));
    }

    private static String vec(Vec3 v) {
        return String.format(Locale.ROOT, "(%.3f, %.3f, %.3f)", clean(v.x, 5e-4), clean(v.y, 5e-4), clean(v.z, 5e-4));
    }

    /** Zero for a value that would print as zero, so a rounding error never shows as "-0.000". */
    private static double clean(double value, double under) {
        return Math.abs(value) < under ? 0 : value;
    }

    /** A rotation's quaternion, its sign chosen so that w is not negative (q and -q are the same turn), so two can be compared by eye. */
    private static String quat(Quaterniondc turn) {
        Quaterniondc q = turn.w() < 0 ? new Quaterniond(-turn.x(), -turn.y(), -turn.z(), -turn.w()) : turn;
        return String.format(Locale.ROOT, "quat (x %.4f, y %.4f, z %.4f, w %.4f)", clean(q.x(), 5e-5), clean(q.y(), 5e-5),
                clean(q.z(), 5e-5), clean(q.w(), 5e-5));
    }

    private static String speed(Vec3 v) {
        return String.format(Locale.ROOT, "%.2f b/s", v.length() * TICKS_A_SECOND);
    }
}
