package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.space.AmbientBiomes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips the client's ambient-particle biome look-up ({@code ClientLevel.doAnimateTick}) while no chunk this level has loaded holds a
 * biome with ambient particles ({@link AmbientBiomes}). Vanilla asks only where the block is not a full collision cube; this answers
 * "full" there instead, so the look-up and its biome zoom never run. Once any loaded chunk, or a biome update of one ({@code /fillbiome},
 * a Spire's restoration), holds such a biome the level asks as vanilla does for as long as it lives. The spot a look-up lands outside
 * loaded chunks reads plains ({@code getUncachedNoiseBiome}), so plains counts from the start.
 */
@Mixin(ClientLevel.class)
abstract class AmbientBiomesMixin {

    @Unique
    private boolean void_reclaimer$ambientBiomes;

    @Unique
    private boolean void_reclaimer$plainsChecked;

    @Inject(method = "onChunkLoaded", at = @At("TAIL"))
    private void void_reclaimer$noteAmbientBiomes(ChunkPos pos, CallbackInfo ci) {
        if (void_reclaimer$ambientBiomes) return;
        LevelChunk chunk = ((ClientLevel) (Object) this).getChunkSource().getChunk(pos.x, pos.z, false);
        if (chunk != null && AmbientBiomes.anyIn(chunk)) void_reclaimer$ambientBiomes = true;
    }

    @WrapOperation(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isCollisionShapeFullBlock(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean void_reclaimer$skipBiomeLookUp(BlockState state, BlockGetter level, BlockPos pos, Operation<Boolean> original) {
        if (!void_reclaimer$plainsChecked) {
            void_reclaimer$plainsChecked = true;
            ClientLevel self = (ClientLevel) (Object) this;
            self.registryAccess().registryOrThrow(Registries.BIOME).getHolder(Biomes.PLAINS).ifPresent(plains -> {
                if (AmbientBiomes.hasParticles(plains)) void_reclaimer$ambientBiomes = true;
            });
        }
        return !void_reclaimer$ambientBiomes || original.call(state, level, pos);
    }
}
