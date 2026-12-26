package com.voidreclaimer.ship;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * Where a body lies in a Bunk, on its back with its head on the pillow, from the bottom centre of the head block and in the Bunk's own frame (a
 * vessel's aboard one). Pure.
 */
public final class BunkPlace {
    /** The tallest body that finds room, in blocks: the length of a whole bed. A Mech lies in one, a Colossus does not. */
    public static final double LONGEST = 2.0;
    /** How high the mattress is, in blocks. */
    static final double MATTRESS = 9.0 / 16.0;
    /** How far from the block's middle the top of the head is: the headboard begins at 5 sixteenths. */
    private static final double CROWN = 0.3;
    /** How far a body's middle is over the mattress, as a share of its width, and its eyes over that. */
    private static final double HALF_DEPTH = 0.25;

    private BunkPlace() {}

    /** Whether a body {@code height} blocks tall has room. */
    public static boolean fits(double height) {
        return height <= LONGEST;
    }

    /** Where the feet of a body {@code height} tall are, its pillow on the side {@code head}. */
    public static Vec3 feet(Direction head, double height, double width) {
        return along(head, CROWN - height).add(0.0, MATTRESS + width * HALF_DEPTH, 0.0);
    }

    /** Where its eyes are, {@code eyeHeight} over its feet when it stands. */
    public static Vec3 eyes(Direction head, double height, double eyeHeight, double width) {
        return along(head, CROWN - height + eyeHeight).add(0.0, MATTRESS + width * 2.0 * HALF_DEPTH, 0.0);
    }

    /** Turns a body that stands and faces south, as a model does at yaw 0, onto its back with its head to {@code head}. */
    public static Quaternionf turn(Direction head) {
        var up = head.step();
        var front = Direction.UP.step();
        var side = up.cross(front, new org.joml.Vector3f());
        return new Quaternionf().setFromNormalized(new Matrix3f(side, up, front));
    }

    private static Vec3 along(Direction head, double far) {
        return new Vec3(head.getStepX() * far, 0.0, head.getStepZ() * far);
    }
}
