package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's beacon screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code BeaconScreen} that keeps its {@code renderBg}).
 * {@code renderBg} draws its texture in one blit over the whole 230 x 219 image, centred, then the five payment items over it; that blit is
 * replaced here, at its own place, by the kit's panel and wells, a pane for each half, the four tier marks and the slashes between the
 * payment items ({@link KitMarks#beacon}). A texture other than vanilla's (another mod's change to the call) keeps its art: the original
 * blit runs and {@link VanillaKit#decline} says why. The buttons are restyled where they draw ({@code BeaconButtonKitMixin},
 * {@code BeaconSpriteButtonKitMixin}); the labels go through the label funnel and keep their light colour and shadow (row
 * n1203i-da-vkit-beacon-labels). It never extends a Screen class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(BeaconScreen.class)
abstract class BeaconScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.BEACON_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.beacon(graphics, screen, x, y);
    }
}
