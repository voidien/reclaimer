package com.voidreclaimer.mixin;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Debug and test tools only: the chunk map's task queues and holders, for {@link GameTestChunkTasksMixin} and {@code debug.ChunkReadout}, and
 * whether a player is near enough a chunk for it to random tick, for {@code debug.RandomTickReadout}.
 */
@Mixin(ChunkMap.class)
public interface ChunkMapAccessor {
    @Accessor("queueSorter")
    ChunkTaskPriorityQueueSorter void_reclaimer$queueSorter();

    @Accessor("mainThreadMailbox")
    ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> void_reclaimer$mainThreadMailbox();

    @Invoker("getChunks")
    Iterable<ChunkHolder> void_reclaimer$chunks();

    /**
     * Vanilla's test in {@code ServerChunkCache.tickChunks}: a non-spectator player within 128 blocks across of the chunk's middle. Called
     * through the method, so Sable's answer for a plot's chunk (whether its vessel has a player tracking it) is the one read.
     */
    @Invoker("anyPlayerCloseEnoughForSpawning")
    boolean void_reclaimer$anyPlayerCloseEnoughForSpawning(ChunkPos pos);
}
