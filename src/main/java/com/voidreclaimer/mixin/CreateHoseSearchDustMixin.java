package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour;
import com.voidreclaimer.dust.DustHose;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No lake of dust is bottomless for a hose pulley, whatever Create's config says, for that would make dust; and its search goes up from a pool
 * of dust as it does from a water source, where it takes a fluid that has no flowing form for a flowing one ({@link DustHose}).
 */
@Mixin(FluidManipulationBehaviour.class)
abstract class CreateHoseSearchDustMixin {
    @Inject(method = "canDrainInfinitely", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$dustRunsOut(Fluid fluid, CallbackInfoReturnable<Boolean> info) {
        if (DustHose.isDust(fluid)) {
            info.setReturnValue(false);
        }
    }

    @ModifyExpressionValue(method = "search", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/fluid/FluidHelper;convertToFlowing(Lnet/minecraft/world/level/material/Fluid;)Lnet/minecraft/world/level/material/Fluid;"))
    private Fluid void_reclaimer$dustNeverFlows(Fluid flowing) {
        return DustHose.isDust(flowing) ? Fluids.EMPTY : flowing;
    }
}
