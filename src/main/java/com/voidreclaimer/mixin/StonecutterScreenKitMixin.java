package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's stonecutter screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code StonecutterScreen}). {@code renderBg} draws
 * its texture in one blit over the whole image (vanilla's line 71); that blit is replaced here, at its own place, by the kit's panel,
 * wells, result well, the recipe list's pane and the scroll strip's track ({@link KitMarks#stonecutter}). The scroll thumb it draws next
 * becomes a kit thumb at the call's own place, vanilla's 12 x 15 at its 41 px travel ({@link KitMarks#listThumb}): live or dim by the
 * sprite vanilla picked, and cyan while it is dragged (vanilla's own {@code scrolling} flag, set by a press on the strip and kept until
 * the next press, read with the left button still down). In {@code renderButtons} each recipe cell's sprite becomes a kit cell at the
 * call's own 16 x 18 place ({@link KitMarks#listCell}). Each only on a screen the kit drew this frame and only for vanilla's sprite ids. A
 * texture other than vanilla's keeps its art: the original blit runs and {@link VanillaKit#decline} says why. It never extends a Screen
 * class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(StonecutterScreen.class)
abstract class StonecutterScreenKitMixin {
    @Shadow
    private boolean scrolling;

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.STONECUTTER_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.stonecutter(graphics, screen, x, y);
    }

    /** {@code renderBg}'s one sprite (vanilla's line 74): the scroll thumb, live or disabled. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitThumb(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        int live = VanillaKitLayout.thumbLive(sprite.toString());
        if (live < 0 || !VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        boolean held = live == 1 && this.scrolling && VanillaKit.leftButtonDown();
        KitMarks.listThumb(graphics, x, y, width, height, live == 1, held);
    }

    /** {@code renderButtons}' one sprite (vanilla's line 117): each recipe cell, chosen, under the mouse or plain. */
    @WrapOperation(method = "renderButtons", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitCell(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        int look = VanillaKitLayout.cellLook(sprite.toString());
        if (look < 0 || !VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.listCell(graphics, x, y, width, height, look);
    }
}
