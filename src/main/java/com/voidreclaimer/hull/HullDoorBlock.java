package com.voidreclaimer.hull;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** A Hull Door: a steel door two blocks tall that opens by hand and by redstone ({@link HullDoors}). */
public class HullDoorBlock extends DoorBlock {
    public HullDoorBlock(BlockSetType type, Properties properties) {
        super(type, properties);
    }

    /**
     * Tells of a move as its second half follows the first, whatever moved it: in a redstone update that is only after the first half's own
     * {@code neighborChanged} is over, so the methods that open a door can't tell.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level.isClientSide() || !old.is(this) || old.getValue(OPEN) == state.getValue(OPEN)) {
            return;
        }
        BlockPos foot = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.immutable() : pos.below();
        BlockState other = level.getBlockState(foot.equals(pos) ? pos.above() : foot);
        if (other.is(this) && other.getValue(OPEN) == state.getValue(OPEN)) {
            boolean open = state.getValue(OPEN);
            HullDoors.tellMoved(level, List.of(foot, foot.above()), open ? 0f : 1f, open ? 1f : 0f);
        }
    }

    /**
     * Follows the other half as it stands now, not as it stood when it sent this update: a listener of the move may have shut the door again
     * between the two, and the halves would then chase each other, open and shut, to the game's update limit.
     */
    @Override
    protected BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos pos, BlockPos facingPos) {
        boolean half = facing == (state.getValue(HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
        return super.updateShape(state, facing, half ? level.getBlockState(facingPos) : facingState, level, pos, facingPos);
    }
}
