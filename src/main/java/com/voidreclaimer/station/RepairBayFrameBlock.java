package com.voidreclaimer.station;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The Repair Bay's frame: a plain block along the edges of a bay's box. Placed or gone, it asks the bays near it to look again. */
public class RepairBayFrameBlock extends Block {
    public RepairBayFrameBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            RepairBays.changed(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            RepairBays.changed(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
