package com.voidreclaimer.debug.showcase;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** A block an exhibit places, from its anchor, with block entity data to load into it if any. */
public record Placed(BlockPos at, BlockState state, @Nullable CompoundTag tag) {
    public Placed(BlockPos at, BlockState state) {
        this(at, state, null);
    }
}
