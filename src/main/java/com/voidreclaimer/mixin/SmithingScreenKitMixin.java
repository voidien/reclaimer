package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The smithing table's error sprite in kit 3, on a screen whose background the kit drew this frame ({@code ItemCombinerScreenKitMixin},
 * {@link VanillaKit#drawnBy}) and only for vanilla's own sprite id: drawn in {@code renderErrorIcon} while all three inputs are in and no
 * recipe takes them, it becomes the kit's refused mark at the call's own place ({@link KitMarks#refused}). Its tooltip stays vanilla's, and
 * so do the empty slots' cycling icons and the armour stand. It never extends a Screen class.
 */
@Mixin(SmithingScreen.class)
abstract class SmithingScreenKitMixin {
    @WrapOperation(method = "renderErrorIcon", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitRefused(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        if (!VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)
                || VanillaKitLayout.ownTexture(sprite.toString(), VanillaKitLayout.COMBINER_ERRORS)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.refused(graphics, x, y, width, height);
    }
}
