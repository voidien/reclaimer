package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.ThinLook;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The anvil's own sprites in kit 3, on a screen whose background the kit drew this frame ({@code ItemCombinerScreenKitMixin},
 * {@link VanillaKit#drawnBy}) and only for vanilla's own sprite ids: the rename field (drawn in {@code renderBg}) becomes a kit 3 text box,
 * {@link ThinLook#TYPING} while a name can be typed and dim-edged while the first slot is empty ({@link VanillaKitLayout#fieldLook}), and
 * the error sprite (drawn in {@code renderErrorIcon} while an input is in and no result) the kit's refused mark ({@link KitMarks#refused}).
 * Both at the wrapped call's own place. The cost line keeps vanilla's colours: its green and its red "Too Expensive!" (0xFF6060) read on
 * the kit's panel and pass the label funnel unchanged (row n1203i-da-vkit-anvil). It never extends a Screen class.
 */
@Mixin(AnvilScreen.class)
abstract class AnvilScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitField(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        ThinLook look = VanillaKitLayout.fieldLook(sprite.toString());
        if (look == null || !VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.field(graphics, x, y, width, height, look);
    }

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
