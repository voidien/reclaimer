package com.voidreclaimer.mixin;

import com.voidreclaimer.space.ZeroGravity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A stalactite whose roof goes stays where it hangs in zero gravity, as sand does ({@link FallingBlockMixin}): pointed dripstone is no
 * {@code FallingBlock}, so it falls from its own scheduled tick. Only the fall is stopped; a stalagmite whose floor goes still breaks, as
 * that is its support, not gravity. A Gravity Generator that lights later does not let a held stalactite fall ({@code HeldFalling} keeps
 * only falling blocks); it falls when its roof is next disturbed under gravity.
 */
@Mixin(PointedDripstoneBlock.class)
abstract class PointedDripstoneMixin {
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/PointedDripstoneBlock;spawnFallingStalactite(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V"), cancellable = true)
    private void void_reclaimer$hangInZeroG(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (ZeroGravity.isZeroG(level, pos)) {
            ci.cancel();
        }
    }
}
