package com.voidreclaimer.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Writes one chunk now, as vanilla does by itself within ten seconds of a change: for {@code body.runner.HandOver}. */
@Mixin(ChunkMap.class)
public interface ChunkMapSaveInvoker {
    @Invoker("save")
    boolean void_reclaimer$save(ChunkAccess chunk);
}
