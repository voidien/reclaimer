package com.voidreclaimer.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Test infrastructure only: whether a block entity at a spot runs this tick, which is what a test waits for on a new ship. */
@Mixin(LevelChunk.class)
public interface LevelChunkInvoker {
    @Invoker("isTicking")
    boolean void_reclaimer$isTicking(BlockPos pos);
}
