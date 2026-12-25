package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A {@link FloatingClutterBlock}'s place in the drawing of a frame. It keeps nothing and does nothing. */
public class FloatingClutterBlockEntity extends BlockEntity {
    public FloatingClutterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLOATING_CLUTTER.get(), pos, state);
    }
}
