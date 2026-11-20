package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.link.FarMenus;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A menu opened from afar is controls only, so the server runs no slot click for it, whatever the menu does with one: the one guard in
 * front of every far screen, an addon's too (the owner's idea n1117k-far-click-guard). Our menus refuse a click themselves as well;
 * a careless addon's no longer moves an item between its machine and the body that way.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class FarMenuClickMixin {
    @WrapOperation(method = "handleContainerClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;clicked(IILnet/minecraft/world/inventory/ClickType;Lnet/minecraft/world/entity/player/Player;)V"))
    private void void_reclaimer$noClickFromAfar(AbstractContainerMenu menu, int slot, int button, ClickType type, Player player,
            Operation<Void> original) {
        if (!FarMenus.far(menu)) {
            original.call(menu, slot, button, type, player);
        }
    }
}
