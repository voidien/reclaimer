package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.voidreclaimer.space.EmptySections;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Deep space chunk saves leave out empty sections, and loads give them back their biome ({@link EmptySections}). */
@Mixin(ChunkSerializer.class)
abstract class ChunkSerializerMixin {
    /** {@code write}'s second boolean says whether the chunk has a section at this height to write; for an empty one, it has not. */
    @ModifyVariable(method = "write", at = @At("STORE"), ordinal = 1)
    private static boolean void_reclaimer$leaveOutEmptySections(boolean hasSection, @Local(argsOnly = true) ServerLevel level,
            @Local(argsOnly = true) ChunkAccess chunk, @Local(ordinal = 1) int index) {
        if (!hasSection) {
            return false;
        }
        Holder<Biome> biome = EmptySections.leftOutBiome(level);
        return biome == null || !EmptySections.leavesOut(chunk, chunk.getSections()[index], biome);
    }

    @Inject(method = "write", at = @At("RETURN"))
    private static void void_reclaimer$markLeftOutSections(ServerLevel level, ChunkAccess chunk,
            CallbackInfoReturnable<CompoundTag> result) {
        EmptySections.mark(level, result.getReturnValue());
    }

    @Inject(method = "read", at = @At("RETURN"))
    private static void void_reclaimer$restoreLeftOutSections(ServerLevel level, PoiManager poiManager, RegionStorageInfo info,
            ChunkPos pos, CompoundTag tag, CallbackInfoReturnable<ProtoChunk> result) {
        EmptySections.restore(level, result.getReturnValue(), tag);
    }
}
