package com.voidreclaimer.fabricator;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Where a {@link StorageLabelBlock}'s filter sits: in the middle of the plate's outer face. Create shows its filter box, and no goggles, while
 * the crosshair is on the slot, so the slot is only the middle and the goggles have the rest; the whole face still takes the click
 * ({@link StorageLabelBlock#useItemOn}).
 */
public class StorageLabelSlot extends ValueBoxTransform.Sided {
    @Override
    protected Vec3 getSouthLocation() {
        return VecHelper.voxelSpace(8, 8, StorageLabelBlock.THICK - 0.5);
    }

    @Override
    protected boolean isSideActive(BlockState state, Direction side) {
        return state.getValue(StorageLabelBlock.FACING) == side;
    }
}
