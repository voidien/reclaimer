package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's furnace screens in kit 3 ({@link VanillaKit}; the furnace, the blast furnace and the smoker, and a mod's screen built on
 * {@code AbstractFurnaceScreen} that passes one of their textures). {@code renderBg} draws the texture it was given in one blit over the
 * whole image, at {@code leftPos}, which the recipe book moves; that blit is replaced here, at its own place, by the kit's panel, wells,
 * result well, empty flame and empty arrow ({@link KitMarks#furnace}). A screen that passes its own texture keeps its art (the owner's q2,
 * 2026-12-03): the original blit runs and {@link VanillaKit#decline} says why. Its two sprite marks, the flame (ordinal 0, drawn only while
 * lit) and the cook arrow (ordinal 1, drawn every frame, 0 wide while not cooking), give way to the kit's only on a screen the kit drew this
 * frame and only for vanilla's own sprite ids; their lit height and filled width are read from the wrapped call ({@code vHeight},
 * {@code uWidth}), so vanilla's progress maths is not repeated. The recipe book, its button and its ghost recipe keep vanilla's look. The
 * wraps leave {@code renderBg} running, so other mods' injections into it still run. It never extends a Screen class; it casts to
 * {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(AbstractFurnaceScreen.class)
abstract class AbstractFurnaceScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.FURNACE_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.furnace(graphics, screen, x, y);
    }

    /** The flame, drawn while the furnace burns: the kit's, lit from the bottom as high as vanilla's sprite would show. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V", ordinal = 0))
    private void void_reclaimer$kitFlame(GuiGraphics graphics, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
            int x, int y, int uWidth, int vHeight, Operation<Void> original) {
        if (!VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)
                || VanillaKitLayout.ownTexture(sprite.toString(), VanillaKitLayout.FURNACE_FLAMES)) {
            original.call(graphics, sprite, textureWidth, textureHeight, u, v, x, y, uWidth, vHeight);
            return;
        }
        KitMarks.furnaceFlame(graphics, x - u, y - v, vHeight, textureHeight);
    }

    /** The cook arrow, drawn every frame: the kit's, filled from the left as far as vanilla's sprite would show. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V", ordinal = 1))
    private void void_reclaimer$kitArrow(GuiGraphics graphics, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
            int x, int y, int uWidth, int vHeight, Operation<Void> original) {
        if (!VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)
                || VanillaKitLayout.ownTexture(sprite.toString(), VanillaKitLayout.FURNACE_ARROWS)) {
            original.call(graphics, sprite, textureWidth, textureHeight, u, v, x, y, uWidth, vHeight);
            return;
        }
        KitMarks.furnaceArrow(graphics, x - u, y - v, uWidth, textureWidth);
    }
}
