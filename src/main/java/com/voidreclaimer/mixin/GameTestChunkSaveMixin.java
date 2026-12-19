package com.voidreclaimer.mixin;

import com.voidreclaimer.gametest.GameTestFilter;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Test infrastructure only: most of a GameTest run went into writing chunks, which are 254 sections tall in deep space. A
 * {@link GameTestFilter#skipsChunkSaves()} run writes none. Chunks still load and unload, but one that unloads is gone: it comes back
 * as the generator made it. A test that needs a chunk must hold a ticket on it, and a test that needs the disk belongs in a restart
 * test; those run with real saves, and CI runs real saves on every push to main. A test that unloads and loads a chunk in process
 * names it first with {@link GameTestFilter#keepSaving} ({@code VesselReloads} does), and that chunk is saved.
 *
 * <p>No test run writes a half-made chunk, real saves or not. There are about 600 of them round each forced area, no test touches
 * them and the generator makes them again the same way, and their data outgrew a 10 GB heap waiting for the disk.
 */
@Mixin(ChunkMap.class)
abstract class GameTestChunkSaveMixin {
    @Inject(method = "save(Lnet/minecraft/world/level/chunk/ChunkAccess;)Z", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$skip(ChunkAccess chunk, CallbackInfoReturnable<Boolean> cir) {
        if (GameTestFilter.skipsChunkSave(chunk instanceof LevelChunk || chunk instanceof ImposterProtoChunk, chunk.getPos().toLong())) {
            cir.setReturnValue(false);
        }
    }
}
