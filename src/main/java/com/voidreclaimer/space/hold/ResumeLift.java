package com.voidreclaimer.space.hold;

import com.voidreclaimer.body.BodyBoxes;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.world.phys.Vec3;

/**
 * How far a body held again from a save must be lifted along its face's axis to stand clear of its ship's blocks: a block built on the
 * spot while its chunk was unloaded would otherwise hold it inside the block until it walked or was let go ({@code Holds.waitForShip}).
 * Pure, so it is tested without a world.
 */
final class ResumeLift {
    /** The most a body is lifted: two heights of a player, enough for a few blocks built over its feet. Past it the body is left where it is. */
    static final double MOST = 4.0;
    private static final double STEP = 0.1;
    /** A body this shallow in a block counts as touching it only: a resting body is not always exactly flush. */
    private static final double TOUCH = 0.01;

    private ResumeLift() {}

    /**
     * The least lift along {@code axis} (a unit vector) that takes {@code body} out of every one of {@code blocks}: zero if it is clear
     * already, empty if no lift up to {@link #MOST} does it.
     */
    static OptionalDouble clear(List<BodyBoxes.Box> body, List<BodyBoxes.Box> blocks, Vec3 axis) {
        for (int step = 0; step * STEP <= MOST + TOUCH; step++) {
            double lift = step * STEP;
            if (BodyBoxes.deepest(TurnedSweep.shifted(body, axis.scale(lift)), blocks) <= TOUCH) {
                return OptionalDouble.of(lift);
            }
        }
        return OptionalDouble.empty();
    }
}
