package com.voidreclaimer.mixin;

import com.voidreclaimer.client.screen.VanillaKit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The base of every vanilla container screen in kit 3 ({@link VanillaKit}): each frame starts with no screen marked as drawn by the kit, so
 * a screen's own background blit decides afresh. One mixin class, one target; it never extends a Screen class.
 */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenKitMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("HEAD"))
    private void void_reclaimer$kitFrameStart(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        VanillaKit.clear();
    }
}
