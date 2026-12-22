package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.voidreclaimer.dust.DustHose;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A hose pulley sets dust down as a pool of its kind ({@link DustHose}), in the place Create's own search finds. It pours none where Create
 * would swallow it: where its config lets pulleys place no fluid, into a lake past its size limit, or where no block can be set.
 */
@Mixin(FluidFillingBehaviour.class)
abstract class CreateHoseFillDustMixin implements DustHose.Pourer {
    @Unique
    private ResourceLocation void_reclaimer$kind;
    @Unique
    private boolean void_reclaimer$notPoured;

    @Override
    public void void_reclaimer$pourKind(ResourceLocation kind) {
        void_reclaimer$kind = kind;
    }

    @Inject(method = "tryDeposit", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$pourDustOrNothing(Fluid fluid, BlockPos root, boolean simulate, CallbackInfoReturnable<Boolean> info) {
        void_reclaimer$notPoured = false;
        if (DustHose.isDust(fluid) && (void_reclaimer$kind == null || !AllConfigs.server().fluids.fluidFillPlaceFluidSourceBlocks.get())) {
            info.setReturnValue(false);
        }
    }

    @ModifyExpressionValue(method = "tryDeposit", at = @At(value = "FIELD",
            target = "Lcom/simibubi/create/content/fluids/transfer/FluidFillingBehaviour;infinite:Z", opcode = org.objectweb.asm.Opcodes.GETFIELD))
    private boolean void_reclaimer$noLakeTakesDust(boolean infinite, @Local(argsOnly = true) Fluid fluid) {
        return infinite && !DustHose.isDust(fluid);
    }

    @WrapOperation(method = "tryDeposit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean void_reclaimer$setPool(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> set, @Local(argsOnly = true) Fluid fluid) {
        if (!DustHose.isDust(fluid)) {
            return set.call(level, pos, state, flags);
        }
        boolean placed = set.call(level, pos, ModBlocks.DUST_POOL.get().defaultBlockState(), flags);
        void_reclaimer$notPoured = !DustHose.poured(level, pos, void_reclaimer$kind);
        return placed;
    }

    @ModifyReturnValue(method = "tryDeposit", at = @At("RETURN"))
    private boolean void_reclaimer$onlyWhatStands(boolean poured) {
        return poured && !void_reclaimer$notPoured;
    }
}
