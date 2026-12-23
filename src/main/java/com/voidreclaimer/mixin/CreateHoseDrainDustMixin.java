package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.fluids.transfer.FluidDrainingBehaviour;
import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour;
import com.voidreclaimer.dust.DustHose;
import com.voidreclaimer.dust.DustPour;
import it.unimi.dsi.fastutil.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * What a hose pulley says it would drain next: a pool of dust with its kind, where Create makes the stack from the fluid alone, which no tank
 * of ours takes ({@link DustHose}). A pool with no kind, which gives nothing, is passed over and left standing.
 */
@Mixin(FluidDrainingBehaviour.class)
abstract class CreateHoseDrainDustMixin implements DustHose.Puller {
    @Shadow
    PriorityQueue<FluidManipulationBehaviour.BlockPosEntry> queue;

    @Override
    public FluidStack void_reclaimer$nextPool() {
        Level level = ((FluidDrainingBehaviour) (Object) this).getWorld();
        return level == null || queue.isEmpty() ? FluidStack.EMPTY : DustPour.take(level, queue.first().pos(), true);
    }

    @Inject(method = "pullNext", at = @At("HEAD"))
    private void void_reclaimer$passOverKindless(BlockPos root, boolean simulate, CallbackInfoReturnable<Boolean> info) {
        Level level = ((FluidDrainingBehaviour) (Object) this).getWorld();
        while (level != null && !queue.isEmpty() && DustHose.isKindless(level, queue.first().pos())) {
            queue.dequeue();
        }
    }

    @ModifyReturnValue(method = "getDrainableFluid", at = @At("RETURN"))
    private FluidStack void_reclaimer$withItsKind(FluidStack drainable) {
        return DustHose.isDust(drainable.getFluid()) ? void_reclaimer$nextPool() : drainable;
    }
}
