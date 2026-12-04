package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's grindstone screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code GrindstoneScreen}). {@code renderBg} draws
 * its texture in one blit over the whole image; that blit is replaced here, at its own place, by the kit's panel, wells, result well, the
 * housing's thin outline and the arrow ({@link KitMarks#grindstone}). The error sprite it draws next (an input in and no result) becomes
 * the kit's refused mark at the call's own place ({@link KitMarks#refused}), on a screen the kit drew this frame and only for vanilla's
 * sprite id. A texture other than vanilla's keeps its art: the original blit runs and {@link VanillaKit#decline} says why. The wrap leaves
 * {@code renderBg} running, so other mods' injections into it still run. It never extends a Screen class; it casts to
 * {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(GrindstoneScreen.class)
abstract class GrindstoneScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.GRINDSTONE_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.grindstone(graphics, screen, x, y);
    }

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitRefused(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        if (!VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)
                || VanillaKitLayout.ownTexture(sprite.toString(), VanillaKitLayout.GRINDSTONE_ERRORS)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.refused(graphics, x, y, width, height);
    }
}
