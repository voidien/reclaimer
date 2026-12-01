package com.voidreclaimer.mixin;

import com.voidreclaimer.debug.LookupTrap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code debug lookups} (i019): hands {@link LookupTrap} every answer of the server's chunk lookup that is an {@link EmptyLevelChunk}.
 * Only Sable gives one out on the server, for a plot chunk nobody holds, so every such answer, from the lookup's memory or not, is a
 * look at a ship's chunk that is not there. At every return of {@code getChunk}, and of {@code getChunkFuture}, whose answer may come later
 * (L213); while the trap is off it reads one flag and does nothing else.
 */
@Mixin(ServerChunkCache.class)
abstract class ChunkLookupTrapMixin {
    @Shadow
    @Final
    ServerLevel level;

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("RETURN"))
    private void void_reclaimer$trapEmptyChunk(int x, int z, ChunkStatus status, boolean load, CallbackInfoReturnable<ChunkAccess> cir) {
        if (LookupTrap.armed() && cir.getReturnValue() instanceof EmptyLevelChunk) {
            LookupTrap.caught(level, x, z);
        }
    }

    @Inject(method = "getChunkFuture(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
    private void void_reclaimer$trapEmptyChunkFuture(int x, int z, ChunkStatus status, boolean load,
                                                     CallbackInfoReturnable<CompletableFuture<ChunkResult<ChunkAccess>>> cir) {
        if (LookupTrap.armed()) {
            LookupTrap.caughtFuture(level, x, z, cir.getReturnValue());
        }
    }
}
