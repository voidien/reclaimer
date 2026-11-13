package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.ship.motion.ClickRewind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Placing or using an item on a block aboard a moving ship the plain reach check refuses gets a second look ({@link ClickRewind}). */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ClickUseReachMixin {
    @WrapOperation(method = "handleUseItemOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;canInteractWithBlock(Lnet/minecraft/core/BlockPos;D)Z"))
    private boolean void_reclaimer$rewindOnShips(ServerPlayer player, BlockPos pos, double slack, Operation<Boolean> original) {
        return original.call(player, pos, slack) || ClickRewind.reachedBefore(player, pos, slack);
    }
}
