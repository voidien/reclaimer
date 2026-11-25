package com.voidreclaimer.dust;

import java.util.OptionalDouble;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Whether a rock lies on the heading of a pulse's echo (the owner's answer of 2026-11-25, row {@code n1124f-echo-through-rock}): the
 * echo's mark is drawn dimmer then, so a player flies round the rock and not into it. The echo says only a direction and a strength, so
 * this looks along the direction from the eyes, in the blocks the client has, for the first one with a collision shape, and counts it
 * as between when it is nearer than the farthest a cloud of that strength can be. Pure over a {@link BlockGetter}, so a GameTest reads
 * real blocks; the HUD asks it each client tick.
 *
 * <p>It walks the blocks itself ({@link BlockGetter#traverseBlocks}) and not {@code Level.clip}, which Sable patches to meet a vessel's
 * blocks too; the player's own vessel is no rock. Blocks the client has not loaded read as air, so the look ends where its chunks do.
 */
public final class EchoRock {
    /** How far along the heading to look, in blocks: beyond the client's loaded chunks the blocks read as air anyway. */
    public static final double REACH = 256.0;
    /** The brightness of a mark with a rock between, against 1 for a clear heading. */
    public static final float DIMMED = 0.4f;

    private EchoRock() {}

    /** The distance from {@code from} to the first block with a collision shape along {@code direction} within {@link #REACH}, or none. */
    public static OptionalDouble firstBlock(BlockGetter level, Vec3 from, Vec3 direction) {
        if (direction.lengthSqr() < 1.0E-6) {
            return OptionalDouble.empty();
        }
        Vec3 to = from.add(direction.normalize().scale(REACH));
        Double found = BlockGetter.traverseBlocks(from, to, level, (blocks, pos) -> {
            BlockState state = blocks.getBlockState(pos);
            return state.getCollisionShape(blocks, pos).isEmpty() ? null : from.distanceTo(Vec3.atCenterOf(pos));
        }, blocks -> null);
        return found == null ? OptionalDouble.empty() : OptionalDouble.of(found);
    }

    /**
     * Whether a rock {@code rockDistance} away on the heading lies between the body and the cloud an echo of {@code strength} came from:
     * only when it is nearer than the farthest that strength allows, since a nearer rock can be beyond a nearer cloud but never past one
     * that is farther.
     */
    public static boolean between(OptionalDouble rockDistance, SensorPulse.Strength strength, double pulseRange) {
        return rockDistance.isPresent() && rockDistance.getAsDouble() < strength.farthest(pulseRange);
    }

    /** True when a rock is between the eyes and the cloud an echo of {@code strength} and {@code direction} came from. */
    public static boolean between(BlockGetter level, Vec3 eyes, Vec3 direction, SensorPulse.Strength strength, double pulseRange) {
        return between(firstBlock(level, eyes, direction), strength, pulseRange);
    }

    /** The brightness the mark is drawn at: {@link #DIMMED} with a rock between, else full. */
    public static float brightness(boolean rockBetween) {
        return rockBetween ? DIMMED : 1f;
    }
}
