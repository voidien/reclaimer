package com.voidreclaimer.space.hold;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.BodyBoxes;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;

/**
 * A big body's hit boxes stood in a frame's own coordinates (held bodies, plan step 6.1): the boxes it flies with
 * ({@link BodyBoxes#place}), upright along the frame's up and turned about it by the body's yaw there, never pitched or rolled, so a
 * Frigate or an addon's skiff stands flat on its deck. Pure, in the ship's coordinates, so it is unit-tested; reading the blocks and the field
 * is the caller's.
 */
public final class BigBoxes {
    /** How deep a box may be in a block and still count as clear of it: a body at rest on a deck touches it. */
    public static final double CLEAR = 1.0E-4;

    private BigBoxes() {}

    /**
     * The turn that stands a body in {@code basis} looking along {@code yaw}, its yaw there in Minecraft's degrees: its own axes to the
     * frame's. On a floor (up +Y, a yaw of 0 facing +Z) it is {@link BodyBoxes#turn} with no pitch, bit for bit the turn it flies with.
     */
    public static Quaterniond turn(FrameLook.Basis basis, float yaw) {
        Vec3 l = basis.left();
        Vec3 u = basis.up();
        Vec3 f = basis.forward();
        // The basis as a turn of the world's own axes: +X to its left, +Y to its up, +Z to the way its yaw of 0 faces.
        Quaterniond stood = new Quaterniond().setFromNormalized(new Matrix3d(l.x, l.y, l.z, u.x, u.y, u.z, f.x, f.y, f.z));
        return stood.mul(BodyBoxes.turn(yaw, 0.0f));
    }

    /**
     * The yaw in {@code basis} of a body that points along {@code ahead}, a way in the frame's coordinates, laid flat onto the face: the
     * yaw {@link #turn} stands it by, so it keeps pointing where it did. 0 where {@code ahead} has no length across the face's up (a body
     * pointing straight into or out of its deck).
     */
    public static float yaw(FrameLook.Basis basis, Vec3 ahead) {
        double left = ahead.dot(basis.left());
        double forward = ahead.dot(basis.forward());
        if (left * left + forward * forward < 1.0E-12) {
            return 0.0f;
        }
        return (float) Math.toDegrees(Math.atan2(-left, forward));
    }

    /**
     * The boxes of the sections {@code fitted} says are there, for a body standing on {@code feet} in {@code basis}, looking along
     * {@code yaw} there: all in the frame's coordinates, to be moved among its blocks as any turned box is ({@link TurnedSweep}).
     */
    public static List<BodyBoxes.Box> stand(Chassis chassis, Predicate<String> fitted, FrameLook.Basis basis, Vec3 feet, float yaw, double scale) {
        return BodyBoxes.place(chassis, fitted, feet, turn(basis, yaw), scale);
    }

    /**
     * Whether a body standing as {@code boxes} fits whole where it is: every corner of every box where {@code inField} says the field
     * reaches, and no box deeper than {@link #CLEAR} in any of {@code blocks}. A body that doesn't fit is not held: it stays a flyer and
     * only feels the pull. A body with no boxes doesn't fit, as there is nothing to stand.
     */
    public static boolean fits(List<BodyBoxes.Box> boxes, List<BodyBoxes.Box> blocks, Predicate<Vec3> inField) {
        if (boxes.isEmpty()) {
            return false;
        }
        for (BodyBoxes.Box box : boxes) {
            for (Vec3 corner : BodyBoxes.corners(box)) {
                if (!inField.test(corner)) {
                    return false;
                }
            }
        }
        return BodyBoxes.deepest(boxes, blocks) <= CLEAR;
    }
}
