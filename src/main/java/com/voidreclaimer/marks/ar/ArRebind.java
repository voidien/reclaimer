package com.voidreclaimer.marks.ar;

import java.util.Objects;
import javax.annotation.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A layer moved to another frame without a jump (docs/design/ui.md, "Display scene API", "Frames and units"; IDEA-005; the
 * {@code display-rebind} PR): {@code setLayer(name, { frame = ..., keepPlace, keepTurn, keepWorld })} works out the layer's place and turn
 * in its new frame from where both frames are at that moment, so it stays where it is in the world ({@code keepPlace}), keeps its world
 * orientation ({@code keepTurn}), or both ({@code keepWorld}). Pure, so a unit test reads it; the server hands it the frames' poses.
 *
 * <p>The frames' axes and a layer's turns are the renderer's ({@code client/render/ar/ArSpace}): a layer's own space reaches the world
 * through its frame's origin and turn, then its place, then its turn of yaw, then pitch, then roll, then its scale. A yaw of 0 faces +z and
 * turns as the player's does ({@code rotateY(-yaw)}), a pitch is nose up ({@code rotateX(-pitch)}), a roll lowers the right side
 * ({@code rotateZ(roll)}). The {@code body} frame is the feet turned by the body's yaw, the {@code head} frame the eyes turned by the look,
 * a {@code vessel} frame the vessel's block coordinates through its pose, the {@code world} frame the world's own. Scale is never changed:
 * it scales the layer's objects about its place, so keeping the place and turn keeps every object where it was.
 */
public final class ArRebind {
    private ArRebind() {}

    /**
     * What a frame change keeps: the layer's place in the world, its world orientation, both ({@code keepWorld}) or neither (a frame
     * change as before: the layer's numbers kept, read in the new frame).
     */
    public record Keep(boolean place, boolean turn) {
        public static final Keep NONE = new Keep(false, false);

        /** Whether it keeps anything. */
        public boolean any() {
            return place || turn;
        }
    }

    /**
     * Where a frame is at a moment: {@code origin} its middle in world coordinates, {@code turn} its axes, its own space to the world's.
     */
    public record Pose(Vector3dc origin, Quaterniondc turn) {
        /** The world frame: the world's own middle and axes. */
        public static final Pose WORLD = new Pose(new Vector3d(), new Quaterniond());
    }

    /** Each frame's pose now, from the player and the vessels: null only for a vessel that can't be found. */
    public interface Frames {
        @Nullable Pose of(ArGroup group);
    }

    /** The {@code body} frame: the feet at {@code x, y, z}, turned by the body's yaw in degrees. */
    public static Pose body(double x, double y, double z, double bodyYaw) {
        return new Pose(new Vector3d(x, y, z), new Quaterniond().rotateY(Math.toRadians(-bodyYaw)));
    }

    /** The {@code head} frame: the eyes at {@code x, y, z}, turned by the look's yaw and its pitch as the game keeps it (degrees, down). */
    public static Pose head(double x, double y, double z, double headYaw, double headDown) {
        return new Pose(new Vector3d(x, y, z), new Quaterniond().rotateY(Math.toRadians(-headYaw)).rotateX(Math.toRadians(headDown)));
    }

    /** A layer's turn of {@code yaw}, then {@code pitch} nose up, then {@code roll}, in degrees: the renderer draws with it ({@code ArSpace.toWorld}). */
    public static Quaterniond turn(double yaw, double pitch, double roll) {
        return new Quaterniond().rotateY(Math.toRadians(-yaw)).rotateX(Math.toRadians(-pitch)).rotateZ(Math.toRadians(roll));
    }

    /**
     * The yaw, pitch and roll in degrees that {@link #turn} makes {@code turn} from: yaw in (-180, 180], pitch in [-90, 90], roll in
     * (-180, 180]. Facing straight up or down, where yaw and roll turn about the same axis, the roll is 0 and the yaw takes it all.
     */
    public static double[] angles(Quaterniondc turn) {
        // turn = Ry(a) Rx(b) Rz(c) with a = -yaw, b = -pitch, c = roll: its third column is (sin a cos b, -sin b, cos a cos b).
        Vector3d forward = turn.transform(new Vector3d(0, 0, 1));
        Vector3d right = turn.transform(new Vector3d(1, 0, 0));
        Vector3d up = turn.transform(new Vector3d(0, 1, 0));
        double b = Math.asin(Math.max(-1, Math.min(1, -forward.y)));
        double a;
        double c;
        if (Math.abs(forward.y) < 1 - 1e-9) {
            a = Math.atan2(forward.x, forward.z);
            c = Math.atan2(right.y, up.y);
        } else {
            // Gimbal lock: with c = 0 the first column is (cos a, 0, -sin a).
            a = Math.atan2(-right.z, right.x);
            c = 0;
        }
        return new double[] {tidy(-Math.toDegrees(a)), tidy(-Math.toDegrees(b)), tidy(Math.toDegrees(c))};
    }

    /** {@code degrees} with -0 and -180 written as 0 and 180, so a round trip reads the same. */
    private static double tidy(double degrees) {
        double out = degrees == 0 ? 0 : degrees;
        return out <= -180 ? out + 360 : out;
    }

    /** Where {@code x, y, z} in {@code frame} is in the world. */
    public static Vector3d toWorld(Pose frame, double x, double y, double z) {
        return frame.turn().transform(new Vector3d(x, y, z)).add(frame.origin());
    }

    /** Where {@code world} is in {@code frame}. */
    public static Vector3d toFrame(Pose frame, Vector3dc world) {
        return frame.turn().transformInverse(new Vector3d(world).sub(frame.origin()));
    }

    /** Whether {@code a} and {@code b} are in the same frame: one word, and for the player's the same anchor, for a vessel's the same vessel. */
    public static boolean sameFrame(ArGroup a, ArGroup b) {
        if (a.frame() != b.frame()) {
            return false;
        }
        return switch (a.frame()) {
            case WORLD -> true;
            case PLAYER -> a.anchor() == b.anchor();
            case VESSEL -> Objects.equals(a.vessel(), b.vessel());
        };
    }

    /**
     * {@code options} with the place and turn {@code keep} keeps: {@code old}'s, in the frame posed {@code from}, read again in the frame
     * posed {@code to}. A field {@code options} gives wins over the kept one (each of {@code x, y, z, yaw, pitch, roll} on its own); the
     * rest of {@code options} is let be.
     */
    public static ArGroup.Options rebind(ArGroup old, Pose from, Pose to, Keep keep, ArGroup.Options options) {
        ArGroup.Options out = options;
        if (keep.place()) {
            Vector3d place = toFrame(to, toWorld(from, old.x(), old.y(), old.z()));
            out = options.x() == null ? out.withX(place.x) : out;
            out = options.y() == null ? out.withY(place.y) : out;
            out = options.z() == null ? out.withZ(place.z) : out;
        }
        if (keep.turn()) {
            Quaterniond world = new Quaterniond(from.turn()).mul(turn(old.yaw(), old.pitch(), old.roll()));
            double[] angles = angles(new Quaterniond(to.turn()).conjugate().mul(world));
            out = options.yaw() == null ? out.withYaw(angles[0]) : out;
            out = options.pitch() == null ? out.withPitch(angles[1]) : out;
            out = options.roll() == null ? out.withRoll(angles[2]) : out;
        }
        return out;
    }
}
