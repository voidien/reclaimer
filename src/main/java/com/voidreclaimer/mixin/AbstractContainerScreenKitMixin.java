package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.debug.FrameCost;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The base of every vanilla container screen in kit 3 ({@link VanillaKit}): each frame starts with no screen marked as drawn by the kit, so
 * a screen's own background blit decides afresh; and a screen whose background the kit drew this frame draws its labels with the label
 * funnel on ({@code GuiGraphicsLabelKitMixin}), timed under {@link FrameCost#VANILLA_KIT_LABELS}. A screen the kit did not draw (Create's,
 * ours, one whose class draws its own background) keeps its labels as they are. ImmediatelyFast's batching ends with an {@code @Inject} at
 * the same {@code renderLabels} call, which chains with this wrap. Just before the labels, with the background drawn, the frame's verdict on
 * the screen's class is noted for {@code /vrclient vanillakit} ({@link VanillaKit#noteVerdict}). One mixin class, one target; it never extends a Screen class.
 */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenKitMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("HEAD"))
    private void void_reclaimer$kitFrameStart(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        VanillaKit.clear();
    }

    @WrapOperation(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
    private void void_reclaimer$kitLabels(AbstractContainerScreen<?> screen, GuiGraphics graphics, int mouseX, int mouseY,
            Operation<Void> original) {
        VanillaKit.noteVerdict(screen);
        if (!VanillaKit.drawnBy(screen)) {
            original.call(screen, graphics, mouseX, mouseY);
            return;
        }
        long started = FrameCost.start();
        VanillaKit.lightLabels(true);
        try {
            original.call(screen, graphics, mouseX, mouseY);
        } finally {
            VanillaKit.lightLabels(false);
            FrameCost.end(FrameCost.VANILLA_KIT_LABELS, started);
        }
    }
}
