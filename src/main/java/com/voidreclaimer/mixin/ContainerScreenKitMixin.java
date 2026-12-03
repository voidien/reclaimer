package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.VanillaKit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's chest screen in kit 3 ({@link VanillaKit}; every chest, barrel, ender chest and mod screen built on {@code ContainerScreen}, the
 * railgun's crate and the Relic Locker among them). {@code renderBg} draws the chest texture in two blits, the rows and then the player's
 * inventory: the first is replaced by the kit's panel and wells over the whole image, the second draws nothing while the kit drew the
 * first. No NeoForge event can skip a background: {@code ContainerScreenEvent.Render.Background} fires after {@code renderBg} has drawn,
 * so only a wrap on the blit itself can draw in its place. The wrap leaves {@code renderBg} running, so other mods' injections into it
 * still run. It never extends a Screen class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(ContainerScreen.class)
abstract class ContainerScreenKitMixin {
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

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 1))
    private void void_reclaimer$kitLowerHalf(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        if (!VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            original.call(graphics, texture, x, y, u, v, width, height);
        }
    }
}
