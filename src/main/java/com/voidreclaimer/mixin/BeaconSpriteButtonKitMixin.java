package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The beacon's confirm and cancel icons in kit 3: both buttons are {@code BeaconSpriteScreenButton}s (package-private, named here by its
 * binary name), whose {@code renderIcon} blits their icon sprite in the 18 px box 2 px inside the button. That blit gives way to the kit's
 * tick or cross ({@link KitMarks#beaconIcon}), dim while the button cannot be pressed, only on a screen the kit drew this frame
 * ({@link VanillaKit#drawnBy} of the open screen) and only for vanilla's two sprite ids. The effect buttons' icons
 * ({@code BeaconPowerButton.renderIcon}, the effects' own pictures) are left alone.
 */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconSpriteScreenButton")
abstract class BeaconSpriteButtonKitMixin {
    @WrapOperation(method = "renderIcon", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitIcon(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        String id = sprite.toString();
        boolean confirm = VanillaKitLayout.BEACON_CONFIRM.equals(id);
        if (!(confirm || VanillaKitLayout.BEACON_CANCEL.equals(id)) || !VanillaKit.drawnBy(Minecraft.getInstance().screen)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.beaconIcon(graphics, x, y, confirm, ((AbstractWidget) (Object) this).active);
    }
}
