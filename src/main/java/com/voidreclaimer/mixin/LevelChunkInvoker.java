package com.voidreclaimer.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Whether a block entity at a spot runs this tick, which a pipe that fills a docked vessel waits for ({@code station/DockFill}), and a test on
 * a new ship. For tests only: taking a block entity's ticker away while it stays in place, as when its chunk stops ticking
 * ({@code PropulsionHoldGameTests}, the dead-man timeout), and giving it back.
 */
@Mixin(LevelChunk.class)
public interface LevelChunkInvoker {
    @Invoker("isTicking")
    boolean void_reclaimer$isTicking(BlockPos pos);

    @Invoker("removeBlockEntityTicker")
    void void_reclaimer$removeBlockEntityTicker(BlockPos pos);

    @Invoker("updateBlockEntityTicker")
    void void_reclaimer$updateBlockEntityTicker(BlockEntity blockEntity);
}
