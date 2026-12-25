package com.voidreclaimer.hull;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How paint lies: the face it is on, its quarter turns there as {@link OnFace} counts them, and whether a mirror turned it round. It is also how a
 * whole block lies whose sides are painted ({@link StenciledPlateBlock}): then {@link #PLAIN} is the block as it was made, and {@link #within} and
 * {@link #onto} take a side's paint from the block's own ways to the world's and back. So a ship, a print or a contraption turns the block's state and
 * every painted side has turned with it.
 */
public record Lying(Direction facing, int turn, boolean flipped) {
    public static final Lying PLAIN = new Lying(Direction.UP, 0, false);

    /** As {@code state}, of a block with {@link MarkingBlock}'s properties, lies. */
    public static Lying of(BlockState state) {
        return new Lying(state.getValue(MarkingBlock.FACING), state.getValue(MarkingBlock.TURN), state.getValue(MarkingBlock.FLIPPED));
    }

    public BlockState in(BlockState state) {
        return state.setValue(MarkingBlock.FACING, facing).setValue(MarkingBlock.TURN, turn).setValue(MarkingBlock.FLIPPED, flipped);
    }

    /** Where its {@code side}, a quarter turn a step clockwise from its top, points in the world. */
    public Direction side(int side) {
        return OnFace.world(facing, OnFace.SIDES[side + turn & 3]);
    }

    /** The way to the right of what it shows, as its texture has it: a flipped one's is its left. */
    public Direction right() {
        return side(flipped ? 3 : 1);
    }

    /** Where {@code local}, a way of the thing as it was made, points now that it lies so. */
    public Direction world(Direction local) {
        return switch (local) {
            case UP -> facing;
            case DOWN -> facing.getOpposite();
            case NORTH -> side(0);
            case SOUTH -> side(2);
            case EAST -> right();
            case WEST -> right().getOpposite();
        };
    }

    /** The way of the thing as it was made that points to {@code world} now. */
    public Direction local(Direction world) {
        for (Direction local : Direction.values()) {
            if (world(local) == world) {
                return local;
            }
        }
        throw new IllegalStateException("nothing of " + this + " points " + world);
    }

    /** How this, on a side of a block as it was made, lies in the world once the block lies as {@code block}. */
    public Lying within(Lying block) {
        Direction to = block.world(facing);
        return new Lying(to, OnFace.turnTo(to, block.world(side(0))), flipped != block.flipped);
    }

    /** How this, in the world, lies on the block as it was made, which lies as {@code block}: the other way round of {@link #within}. */
    public Lying onto(Lying block) {
        Direction to = block.local(facing);
        return new Lying(to, OnFace.turnTo(to, block.local(side(0))), flipped != block.flipped);
    }
}
