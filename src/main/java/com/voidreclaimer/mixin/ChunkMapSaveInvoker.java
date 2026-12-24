package com.voidreclaimer.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Writes one chunk now, as vanilla does by itself within ten seconds of a change: for {@code body.runner.HandOver}. */
@Mixin(ChunkMap.class)
public interface ChunkMapSaveInvoker {
    @Invoker("save")
    boolean void_reclaimer$save(ChunkAccess chunk);

    /** The chunks that are no longer loaded and not handed to the disk yet. */
    @Accessor("pendingUnloads")
    Long2ObjectLinkedOpenHashMap<ChunkHolder> void_reclaimer$pendingUnloads();
}
