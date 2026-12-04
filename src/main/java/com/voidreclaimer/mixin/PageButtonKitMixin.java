package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The lectern book's page arrows in kit 3 (row n1203i-da-vkit-lectern): {@code PageButton.renderWidget}'s one sprite (23 x 13, vanilla's
 * line 37) gives way to a kit page arrow at the call's own place ({@link KitMarks#pageArrow}; lit by vanilla's own choice of the
 * highlighted sprite, read from its id by {@link VanillaKitLayout#pageArrow}), only while the screen open is a lectern the kit drew this
 * frame (widgets draw after the book's background). The book read from the hand and the book and quill keep vanilla's arrows, and any
 * sprite id but vanilla's four keeps its art.
 */
@Mixin(PageButton.class)
abstract class PageButtonKitMixin {
    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitPageArrow(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        VanillaKitLayout.PageArrow arrow = VanillaKitLayout.pageArrow(sprite.toString());
        Screen screen = Minecraft.getInstance().screen;
        if (arrow == null || !(screen instanceof LecternScreen) || !VanillaKit.drawnBy(screen)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.pageArrow(graphics, x, y, arrow);
    }
}
