package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's brewing stand screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code BrewingStandScreen} that keeps its
 * {@code renderBg}). {@code renderBg} draws its texture in one blit over the whole image, centred; that blit is replaced here, at its own
 * place, by the kit's panel and wells, the fuel's pipe and coil, the tubes to the bottles, the empty trough, the bubble column's glass, the
 * empty down arrow and the hints over empty wells ({@link KitMarks#brewing}). A texture other than vanilla's (another mod's change to the
 * call) keeps its art: the original blit runs and {@link VanillaKit#decline} says why. Its three sprite marks, the fuel bar (ordinal 0,
 * drawn while there is fuel), the brew progress (ordinal 1) and the bubbles (ordinal 2, both drawn only while brewing and longer than 0),
 * give way to the kit's only on a screen the kit drew this frame and only for vanilla's own sprite ids; their sizes are read from the
 * wrapped call ({@code uWidth}, {@code vHeight}), so vanilla's maths (the fuel of 20, the brew of 400 ticks, the bubbles' cycle) is not
 * repeated. It never extends a Screen class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(BrewingStandScreen.class)
abstract class BrewingStandScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.BREWING_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.brewing(graphics, screen, x, y);
    }

    /** The fuel bar, drawn while there is fuel: the kit's trough, lit from the left as far as vanilla's sprite would show. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V", ordinal = 0))
    private void void_reclaimer$kitFuel(GuiGraphics graphics, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
            int x, int y, int uWidth, int vHeight, Operation<Void> original) {
        if (void_reclaimer$vanillas(sprite, VanillaKitLayout.BREWING_FUEL)) {
            KitMarks.brewingFuel(graphics, x - u, y - v, uWidth, textureWidth);
            return;
        }
        original.call(graphics, sprite, textureWidth, textureHeight, u, v, x, y, uWidth, vHeight);
    }

    /** The brew's progress, drawn while brewing: the kit's down arrow, filled from the top as far as vanilla's sprite would show. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V", ordinal = 1))
    private void void_reclaimer$kitProgress(GuiGraphics graphics, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
            int x, int y, int uWidth, int vHeight, Operation<Void> original) {
        if (void_reclaimer$vanillas(sprite, VanillaKitLayout.BREWING_PROGRESS)) {
            KitMarks.brewingArrow(graphics, x - u, y - v, vHeight, textureHeight);
            return;
        }
        original.call(graphics, sprite, textureWidth, textureHeight, u, v, x, y, uWidth, vHeight);
    }

    /** The bubbles, drawn while brewing: the kit's dots, the column shown from the trough up as high as vanilla's sprite would show. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V", ordinal = 2))
    private void void_reclaimer$kitBubbles(GuiGraphics graphics, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
            int x, int y, int uWidth, int vHeight, Operation<Void> original) {
        if (void_reclaimer$vanillas(sprite, VanillaKitLayout.BREWING_BUBBLES)) {
            KitMarks.brewingBubbles(graphics, x - u, y - v, vHeight, textureHeight);
            return;
        }
        original.call(graphics, sprite, textureWidth, textureHeight, u, v, x, y, uWidth, vHeight);
    }

    /** Whether the kit draws in place of this sprite: on a screen the kit drew this frame, and only for vanilla's own id. */
    private boolean void_reclaimer$vanillas(ResourceLocation sprite, Set<String> vanilla) {
        return VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this) && !VanillaKitLayout.ownTexture(sprite.toString(), vanilla);
    }
}
