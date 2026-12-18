package com.voidreclaimer.mixin;

import com.voidreclaimer.debug.RandomTickWatch;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * {@code /void_reclaimer debug randomtick watch}'s count (backlog item n1201g-randomtick-count): the two calls in {@code tickChunk} that
 * give a picked block its random tick (its state's {@code randomTick}, its fluid's) pass their position through here, unchanged. A
 * {@code ModifyArg} with the position alone in hand, so the hook makes nothing: with no watch running it reads one static field
 * ({@link RandomTickWatch#on}) and branches, and the position goes on as it came. Read only. Sable's plots are ticked by this same method,
 * so a ship's block is counted too.
 */
@Mixin(ServerLevel.class)
abstract class RandomTickWatchMixin {
    @ModifyArg(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;randomTick"
            + "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"), index = 1)
    private BlockPos void_reclaimer$countStateTick(BlockPos pos) {
        if (RandomTickWatch.on) {
            RandomTickWatch.ticked((ServerLevel) (Object) this, pos, false);
        }
        return pos;
    }

    @ModifyArg(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;randomTick"
            + "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"), index = 1)
    private BlockPos void_reclaimer$countFluidTick(BlockPos pos) {
        if (RandomTickWatch.on) {
            RandomTickWatch.ticked((ServerLevel) (Object) this, pos, true);
        }
        return pos;
    }
}
