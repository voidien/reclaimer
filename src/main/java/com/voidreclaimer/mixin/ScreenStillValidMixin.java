package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.ship.motion.ClickRewind;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A player's open screen is checked once a tick for reach: that check is a screen's, so a block aboard a fast ship gets the rewind ({@link ClickRewind}). */
@Mixin(ServerPlayer.class)
abstract class ScreenStillValidMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean void_reclaimer$screenRewind(AbstractContainerMenu menu, Player player, Operation<Boolean> original) {
        return ClickRewind.screenCheck(() -> original.call(menu, player));
    }
}
