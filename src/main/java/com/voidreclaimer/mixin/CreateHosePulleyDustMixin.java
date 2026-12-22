package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.hosePulley.HosePulleyFluidHandler;
import com.simibubi.create.content.fluids.transfer.FluidDrainingBehaviour;
import com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustHose;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A Create hose pulley's tank takes dust with a kind, though dust has no block of its own, and pours it with that kind; and it pulls no pool
 * up that its tank, or whoever drains it, would not take ({@link DustHose}). Every other fluid goes on to Create's own code.
 */
@Mixin(HosePulleyFluidHandler.class)
abstract class CreateHosePulleyDustMixin {
    @Shadow
    private SmartFluidTank internalTank;

    @ModifyExpressionValue(method = "fill", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/fluid/FluidHelper;hasBlockState(Lnet/minecraft/world/level/material/Fluid;)Z"))
    private boolean void_reclaimer$takeDust(boolean hasBlock, @Local(argsOnly = true) FluidStack resource) {
        return hasBlock || DustFluid.kindOf(resource).isPresent();
    }

    @WrapOperation(method = "fill", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/transfer/FluidFillingBehaviour;tryDeposit(Lnet/minecraft/world/level/material/Fluid;Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean void_reclaimer$pourItsKind(FluidFillingBehaviour filler, Fluid fluid, BlockPos root, boolean simulate, Operation<Boolean> deposit,
            @Local(argsOnly = true) FluidStack resource) {
        DustHose.Pourer pourer = (DustHose.Pourer) filler;
        pourer.void_reclaimer$pourKind(DustFluid.kindOf(resource).orElse(null));
        try {
            return deposit.call(filler, fluid, root, simulate);
        } finally {
            pourer.void_reclaimer$pourKind(null);
        }
    }

    @WrapOperation(method = "drainInternal", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/transfer/FluidDrainingBehaviour;pullNext(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean void_reclaimer$pullOnlyWhatFits(FluidDrainingBehaviour drainer, BlockPos root, boolean simulate, Operation<Boolean> pull,
            @Local(argsOnly = true) FluidStack wanted) {
        FluidStack next = ((DustHose.Puller) drainer).void_reclaimer$nextPool();
        if (!next.isEmpty() && !DustHose.mayPull(internalTank.getFluid(), next, wanted)) {
            return false;
        }
        return pull.call(drainer, root, simulate);
    }
}
