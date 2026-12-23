package com.voidreclaimer.hull;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block that lies in one of the {@link PlateShape}s: a hull plate ({@link ShapedPlateBlock}), or a wired plate, a lamp or a window
 * (hull-shapes-working). The shape and the way it is turned are in its state, so a ship's physics gives each its own collision. What the shape
 * is made of stays the block's own: its light, its power, its water. A wrench turns it to the next way round.
 */
public interface ShapedBlock extends IWrenchable {
    /** Where a slope's high side is, the side a panel stands against, or the way a lying pillar runs. */
    DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The shape's other half: hung upside down, or laid on its side ({@link PlateShape.Way#UPRIGHT}). */
    EnumProperty<Half> HALF = BlockStateProperties.HALF;

    /** The shapes this block comes in: a constant of its class, for the block's states are made before its fields are. */
    EnumProperty<PlateShape> shapeProperty();

    /** The shape {@code state} lies in; null when it is no shaped block. */
    @Nullable
    static PlateShape shape(BlockState state) {
        return state.getBlock() instanceof ShapedBlock shaped ? state.getValue(shaped.shapeProperty()) : null;
    }

    static PlateTurn turn(BlockState state) {
        return new PlateTurn(state.getValue(FACING), state.getValue(HALF));
    }

    /** {@code state}, of a shaped block, in {@code shape} and turned by {@code turn}. */
    static BlockState lay(BlockState state, PlateShape shape, PlateTurn turn) {
        return state.setValue(((ShapedBlock) state.getBlock()).shapeProperty(), shape).setValue(FACING, turn.facing()).setValue(HALF, turn.half());
    }

    /** The shape as it goes in for a player who places it: turned by where they look and what they click ({@link PlateTurn#placed}). */
    @Nullable
    default BlockState placed(BlockPlaceContext context, PlateShape shape) {
        BlockState state = ((Block) this).getStateForPlacement(context);
        BlockPos pos = context.getClickedPos();
        Vec3 hit = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        return state == null ? null : lay(state, shape, PlateTurn.placed(shape, context.getClickedFace(), context.getHorizontalDirection(), hit));
    }

    /** The same block turned to its next way round ({@link PlateTurn#next}). Every way it can lie comes up. */
    static BlockState turned(BlockState state) {
        PlateShape shape = shape(state);
        return lay(state, shape, turn(state).next(shape));
    }

    /**
     * Whether a click with {@code stack} is a wrench's. A block that answers every other click (a readout) passes this one on from its
     * {@code useItemOn}, or the game would never ask the wrench.
     */
    static boolean wrench(net.minecraft.world.item.ItemStack stack) {
        return com.simibubi.create.AllItems.WRENCH.isIn(stack);
    }

    @Override
    default InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (!context.getLevel().isClientSide) {
            context.getLevel().setBlock(context.getClickedPos(), turned(state), Block.UPDATE_ALL);
            IWrenchable.playRotateSound(context.getLevel(), context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    static VoxelShape boxes(BlockState state) {
        return shape(state).boxes(state.getValue(FACING), state.getValue(HALF));
    }

    static BlockState rotated(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    static BlockState mirrored(BlockState state, Mirror mirror) {
        Direction facing = state.getValue(FACING);
        if (shape(state).way() != PlateShape.Way.CORNER) {
            return state.setValue(FACING, mirror.mirror(facing));
        }
        // A corner lies between its facing and the side left of that: mirrored, the two change places.
        Direction a = mirror.mirror(facing);
        Direction b = mirror.mirror(facing.getCounterClockWise());
        return state.setValue(FACING, a.getCounterClockWise() == b ? a : b);
    }
}
