package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.VanillaKit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's shulker box screen in kit 3 ({@link VanillaKit}; every shulker box, and a mod's screen built on {@code ShulkerBoxScreen}),
 * its image 167 tall (vanilla adds one to the usual 166).
 * {@code renderBg} draws its texture in one blit over the whole image, replaced here by the kit's panel and wells ({@link VanillaKit#draw})
 * at the blit's own place. The wrap leaves {@code renderBg} running, so other mods' injections into it still run. It never extends a
 * Screen class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(ShulkerBoxScreen.class)
abstract class ShulkerBoxScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
    }
}
