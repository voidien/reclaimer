package com.voidreclaimer.fabricator;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Where a {@link StorageLabelBlock}'s filter sits: in the middle of the plate's outer face. The whole face takes the click. */
public class StorageLabelSlot extends ValueBoxTransform.Sided {
    @Override
    protected Vec3 getSouthLocation() {
        return VecHelper.voxelSpace(8, 8, StorageLabelBlock.THICK - 0.5);
    }

    @Override
    protected boolean isSideActive(BlockState state, Direction side) {
        return state.getValue(StorageLabelBlock.FACING) == side;
    }

    /** A click beside the drawn item counts too: the plate is nothing but the slot. */
    @Override
    public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 localHit) {
        return isSideActive(state, getSide());
    }
}
