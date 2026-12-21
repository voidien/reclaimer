package com.voidreclaimer.mixin;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustPour;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dust out of and back into an open Create pipe end keeps its kind ({@link DustPour}). Create 6.0.10's {@code OpenEndedPipe} builds the
 * world block from the fluid alone ({@code createLegacyBlock}) and refuses a fluid that does not flow, and drains a block into a stack of the
 * bare fluid, so the dust kind, a data component, would be lost both ways. Only dust and our dust pool are taken over; every other fluid and
 * block goes on to Create's own code.
 */
@Mixin(OpenEndedPipe.class)
abstract class CreateOpenPipeDustMixin {
    @Inject(method = "provideFluidToSpace", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$pourDust(FluidStack stack, boolean simulate, CallbackInfoReturnable<Boolean> info) {
        OpenEndedPipe self = (OpenEndedPipe) (Object) this;
        if (self.getWorld() != null && DustFluid.kindOf(stack).isPresent()) {
            info.setReturnValue(DustPour.pour(self.getWorld(), self.getOutputPos(), stack, simulate));
        }
    }

    @Inject(method = "removeFluidFromSpace", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$takeDust(boolean simulate, CallbackInfoReturnable<FluidStack> info) {
        OpenEndedPipe self = (OpenEndedPipe) (Object) this;
        if (self.getWorld() != null && DustPour.isPool(self.getWorld(), self.getOutputPos())) {
            info.setReturnValue(DustPour.take(self.getWorld(), self.getOutputPos(), simulate));
        }
    }
}
