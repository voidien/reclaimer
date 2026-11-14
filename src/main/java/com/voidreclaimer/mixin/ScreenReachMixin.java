package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.voidreclaimer.ship.motion.ClickRewind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A reach check an open screen makes ({@code stillValid}, inside {@link ScreenStillValidMixin}) that refuses a block aboard a ship gets a
 * second look with the ship where it was in the last ticks ({@link ClickRewind}); every other reach check is left as it is.
 */
@Mixin(Player.class)
abstract class ScreenReachMixin {
    @ModifyReturnValue(method = "canInteractWithBlock(Lnet/minecraft/core/BlockPos;D)Z", at = @At("RETURN"))
    private boolean void_reclaimer$rewindForScreens(boolean reached, BlockPos pos, double slack) {
        return reached || ClickRewind.inScreenCheck() && (Object) this instanceof ServerPlayer player && ClickRewind.reachedBefore(player, pos, slack);
    }
}
