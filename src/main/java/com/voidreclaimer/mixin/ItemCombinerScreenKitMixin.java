package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaMarkShapes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's anvil and smithing table screens in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code ItemCombinerScreen} that
 * passes one of their textures). {@code renderBg} draws the texture its subclass passed in one blit over the whole image; that blit is
 * replaced here, at its own place, by the kit's panel, wells, result well and the screen's marks ({@link KitMarks#combiner}, by the
 * texture's mark table, {@link VanillaMarkShapes#combinerMarks}). A screen that passes its own texture keeps its art (the owner's q2,
 * 2026-12-03): the original blit runs and {@link VanillaKit#decline} says why. The error sprite each subclass draws next, and the anvil's
 * rename field, give way in their own classes' mixins ({@code AnvilScreenKitMixin}, {@code SmithingScreenKitMixin}). The wrap leaves
 * {@code renderBg} running, so other mods' injections into it still run. It never extends a Screen class; it casts to
 * {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(ItemCombinerScreen.class)
abstract class ItemCombinerScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        VanillaMarkShapes.CombinerMarks marks = VanillaMarkShapes.combinerMarks(texture.toString());
        if (marks == null) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.combiner(graphics, screen, x, y, marks);
    }
}
