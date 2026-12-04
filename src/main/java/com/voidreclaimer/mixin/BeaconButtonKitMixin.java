package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.ThinLook;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The beacon's buttons' faces in kit 3: every button on {@code BeaconScreen} (the effect buttons, the confirm and the cancel) is a
 * {@code BeaconScreenButton}, a package-private nested class named here by its binary name, whose {@code renderWidget} blits one of four
 * sprites (disabled, selected, highlighted, plain) over its 22 px square before drawing its icon. That blit gives way to a kit 3 thin control
 * in the same place ({@link KitMarks#beaconButton}, the look by {@link VanillaKitLayout#beaconLook}), only on a screen the kit drew this
 * frame ({@link VanillaKit#drawnBy} of the open screen; widgets draw after {@code renderBg}) and only for vanilla's four sprite ids, so a
 * beacon screen left alone, or a mod's button sprite, keeps its art. The effect icons drawn on it next are vanilla's own.
 */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconScreenButton")
abstract class BeaconButtonKitMixin {
    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitFace(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        ThinLook look = VanillaKitLayout.beaconLook(sprite.toString());
        if (look == null || !VanillaKit.drawnBy(Minecraft.getInstance().screen)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.beaconButton(graphics, x, y, width, height, look);
    }
}
