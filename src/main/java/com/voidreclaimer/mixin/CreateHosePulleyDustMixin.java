package com.voidreclaimer.mixin;

import com.simibubi.create.content.fluids.transfer.FluidDrainingBehaviour;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A Create hose pulley finds nothing to drain in a pool of dust. It makes its fluid stack from the block's fluid alone, so the pool would come
 * up as dust of no kind, which no tank of ours takes: ten dust lost. An open pipe end drains a pool with its kind
 * ({@link com.voidreclaimer.dust.DustPour}). Every other block goes on to Create's own check.
 */
@Mixin(FluidDrainingBehaviour.class)
abstract class CreateHosePulleyDustMixin {
    @ModifyVariable(method = "canPullFluidsFrom", at = @At("HEAD"), argsOnly = true)
    private BlockState void_reclaimer$leaveDustPools(BlockState state) {
        return state.is(ModBlocks.DUST_POOL.get()) ? Blocks.AIR.defaultBlockState() : state;
    }
}
