package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArRebind;
import com.voidreclaimer.marks.ar.ArShape;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Where a layer of the {@code world} display lies (docs/design/ui.md, "Display scene API"; the {@code ar-render} PR): a layer's own space
 * to world coordinates, by its frame, then its place, turn and scale. Pure, so a unit test reads it; the renderer ({@link ArRenderer})
 * hands it the player and the vessels as the frame is drawn.
 *
 * <p>Turns follow the player's own: a yaw of 0 faces +z (south), and a yaw turns as the player's does; a pitch is nose up; a roll lowers
 * the right side. A layer turns by yaw, then pitch, then roll, scales, then moves to its place (ar-model's rule), all in its frame.
 */
public final class ArSpace {
    private ArSpace() {}

    /**
     * The local player as this frame draws it.
     *
     * @param body     its interpolated place (the feet), the {@code body} frame's middle
     * @param bodyYaw  the body's yaw in degrees, the {@code body} frame's turn
     * @param eye      its eyes, the {@code head} frame's middle
     * @param headYaw  the look's yaw in degrees
     * @param headDown the look's pitch as the game keeps it: degrees, positive looking down
     */
    public record View(Vector3dc body, double bodyYaw, Vector3dc eye, double headYaw, double headDown) {}

    /** Where a vessel is drawn this frame. */
    public interface Vessels {
        /**
         * Fills {@code origin} with where the vessel's block coordinates 0, 0, 0 are drawn and {@code turn} with its turn; false for a vessel
         * the client does not have (or an id that is none), which is not drawn.
         */
        boolean pose(String vessel, Vector3d origin, Quaterniond turn);
    }

    /**
     * Fills {@code out} with the layer's own space to world coordinates: its frame's middle and turn, then its place, yaw, pitch, roll and
     * scale. False, with {@code out} unset, when the layer is in a vessel's frame and the vessel is not here (or names none).
     */
    public static boolean toWorld(ArGroup group, View view, Vessels vessels, Matrix4d out) {
        ArRebind.Pose frame = switch (group.frame()) {
            case WORLD -> ArRebind.Pose.WORLD;
            case PLAYER -> group.anchor() == ArGroup.Anchor.HEAD
                    ? ArRebind.head(view.eye().x(), view.eye().y(), view.eye().z(), view.headYaw(), view.headDown())
                    : ArRebind.body(view.body().x(), view.body().y(), view.body().z(), view.bodyYaw());
            case VESSEL -> {
                Vector3d origin = new Vector3d();
                Quaterniond turn = new Quaterniond();
                yield group.vessel() != null && vessels.pose(group.vessel(), origin, turn) ? new ArRebind.Pose(origin, turn) : null;
            }
        };
        if (frame == null) {
            return false;
        }
        // The frame's poses and the layer's turn are the server's (ArRebind), so a layer kept in place across a frame change is drawn there.
        out.translation(frame.origin()).rotate(frame.turn()).translate(group.x(), group.y(), group.z())
                .rotate(ArRebind.turn(group.yaw(), group.pitch(), group.roll())).scale(group.scale());
        return true;
    }

    /** A shape's place in its layer: its centre (a line's or arrow's start), ar-model's {@code x, y, z}. */
    public static Vector3d place(ArShape.Form form, Vector3d out) {
        return switch (form) {
            case ArShape.Box box -> out.set(box.x(), box.y(), box.z());
            case ArShape.Sphere sphere -> out.set(sphere.x(), sphere.y(), sphere.z());
            case ArShape.Cylinder cylinder -> out.set(cylinder.x(), cylinder.y(), cylinder.z());
            case ArShape.Line line -> out.set(line.x(), line.y(), line.z());
            case ArShape.Text text -> out.set(text.x(), text.y(), text.z());
            case ArShape.Block block -> out.set(block.x(), block.y(), block.z());
            case ArShape.Item item -> out.set(item.x(), item.y(), item.z());
            case ArShape.Mesh mesh -> out.set(0, 0, 0);
            case ArShape.Feed feed -> out.set(feed.x(), feed.y(), feed.z());
        };
    }

    /** Whether a shape whose place lies at {@code place} (world coordinates) is drawn for a player at {@code player}: {@code cc.arDistance}. */
    public static boolean within(Vector3dc place, Vector3dc player, double distance) {
        return place.distanceSquared(player) <= distance * distance;
    }
}
