package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's crafting table screen in kit 3 ({@link VanillaKit}; the crafting table, and a mod's screen built on {@code CraftingScreen}).
 * {@code renderBg} draws its texture in one blit over the whole image, at {@code leftPos}, which the recipe book moves; that blit is
 * replaced here, at its own place, by the kit's panel and wells ({@link VanillaKit#draw}) and the kit's marks ({@link KitMarks#crafting}): a
 * result well round the result slot and a static arrow, drawn only while no slot of the menu stands where it would. The recipe book, its
 * button and its ghost recipe keep vanilla's look. The wrap leaves {@code renderBg} running, so other mods' injections into it still run.
 * It never extends a Screen class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(CraftingScreen.class)
abstract class CraftingScreenKitMixin {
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
        KitMarks.crafting(graphics, screen, x, y);
    }
}
