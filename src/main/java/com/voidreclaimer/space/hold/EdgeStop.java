package com.voidreclaimer.space.hold;

import com.voidreclaimer.body.BodyBoxes;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A sneaking body's move where blocks that are not its frame's are near, each turned as it is there, so the floor can lean. It stops at an
 * edge as {@link FrameSweep#backOff} has it, and stays there: on a floor that leans, the pull left once the move across is cut would slide
 * it down over the edge, and a walk up the lean has a share along up that vanilla's rule takes for a jump. Pure, in the frame's coordinates,
 * so it is unit tested.
 */
final class EdgeStop {
    /** A speed off the floor below this is no jump: a walk is along the floor, less the pull into it. */
    private static final double JUMP = 1.0E-4;

    private EdgeStop() {}

    /**
     * {@link TurnedSweep#sweep(Vec3, Vec3, double, double, List, List, Vec3, double, Vec3, boolean)} for a body sneaking upright on
     * {@code face}'s axis. A move that would still end off the floor it began on is made again level and then straight down, which slides
     * nowhere, and where that ends off it too the body stays where it stood.
     *
     * @param stood the face the body stood on before the move, null if it stood on none
     */
    static TurnedSweep.Swept sweep(Direction face, Vec3 feet, double width, double height, List<AABB> parts, List<BodyBoxes.Box> more,
            Vec3 velocity, double step, @Nullable Vec3 stood) {
        Vec3 up = HoldRule.axis(face);
        AABB box = FrameSweep.bodyBox(face, feet, width, height);
        Vec3 move = FrameSweep.backOff(box, parts, more, velocity, face, step, stood != null);
        TurnedSweep.Swept swept = TurnedSweep.sweep(up, feet, width, height, parts, more, move, step, stood, false);
        if (stood == null || velocity.dot(stood) > JUMP || FrameSweep.overNothing(box, parts, more, face, step)
                || !FrameSweep.overNothing(box.move(swept.move()), parts, more, face, step)) {
            return new TurnedSweep.Swept(swept.move(), heldBack(velocity, move, swept.speed()), swept.grounded(), swept.hitUp(), swept.hitAcross(),
                    swept.ground());
        }
        Vec3 sinking = velocity.subtract(up.scale(Math.max(0.0, velocity.dot(up))));
        TurnedSweep.Swept level = TurnedSweep.level(up, feet, width, height, parts, more,
                FrameSweep.backOff(box, parts, more, sinking, face, step, true));
        if (level != null && level.grounded() && !FrameSweep.overNothing(box.move(level.move()), parts, more, face, step)) {
            return level;
        }
        return new TurnedSweep.Swept(Vec3.ZERO, Vec3.ZERO, true, true, false, stood);
    }

    /** The speed after a back-off: on each axis what was wanted where the move went as far as it was let, what the sweep kept where a block stopped it. */
    private static Vec3 heldBack(Vec3 wanted, Vec3 moved, Vec3 kept) {
        return new Vec3(heldBack(wanted.x, moved.x, kept.x), heldBack(wanted.y, moved.y, kept.y), heldBack(wanted.z, moved.z, kept.z));
    }

    static double heldBack(double wanted, double moved, double kept) {
        return Math.abs(kept - moved) > 1.0E-7 ? kept : wanted;
    }
}
