package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.voidreclaimer.ship.MovedTanks;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves a tank of several blocks whole ({@link MovedTanks}) wherever Sable moves blocks: it saves each block entity in the old place and loads that in the new one. */
@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
abstract class ShipMoveTanksMixin {
    @Inject(method = "moveBlocks", at = @At("HEAD"))
    private static void void_reclaimer$findTanks(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> blocks, CallbackInfo ci,
            @Share("tanks") LocalRef<MovedTanks> tanks) {
        tanks.set(MovedTanks.among(level, transform.getLevel(), blocks, transform::apply));
    }

    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/BlockEntity;saveWithFullMetadata(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;"))
    private static CompoundTag void_reclaimer$saveMoved(BlockEntity entity, HolderLookup.Provider registries, Operation<CompoundTag> save, @Share("tanks") LocalRef<MovedTanks> tanks) {
        return tanks.get() != null && entity instanceof FluidTankBlockEntity tank ? tanks.get().saved(tank, each -> save.call(each, registries)) : save.call(entity, registries);
    }

    @Inject(method = "moveBlocks", at = @At("RETURN"))
    private static void void_reclaimer$tanksLanded(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> blocks, CallbackInfo ci,
            @Share("tanks") LocalRef<MovedTanks> tanks) {
        if (tanks.get() != null) {
            tanks.get().landed();
        }
    }
}
