package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's cartography table screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code CartographyTableScreen}).
 * {@code renderBg} draws its texture in one blit over the whole image; that blit is replaced here, at its own place, by the kit's panel,
 * wells, result well, plus and arrow ({@link KitMarks#cartography}). Its two error sprites (a locked map with paper or a pane, a map at the
 * largest scale with paper) become the kit's refused mark ({@link KitMarks#refused}), and in {@code renderResultingMap} the map, copies' and
 * scaled map's sprites become solid kit cards ({@link KitMarks#mapCard}) and the locked sprite a kit padlock ({@link KitMarks#padlock}), each
 * at the wrapped call's own place, on a screen the kit drew this frame and only for vanilla's sprite ids. The map's own pixels are vanilla's
 * and drawn on the cards as before. A texture other than vanilla's keeps its art: the original blit runs and {@link VanillaKit#decline}
 * says why. It never extends a Screen class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(CartographyTableScreen.class)
abstract class CartographyTableScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.CARTOGRAPHY_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.cartography(graphics, screen, x, y);
    }

    /** Both of {@code renderBg}'s error sprites (vanilla's lines 65 and 71, ordinals 0 and 1): the refused mark over the arrow. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"), require = 2)
    private void void_reclaimer$kitRefused(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        if (!VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)
                || VanillaKitLayout.ownTexture(sprite.toString(), VanillaKitLayout.CARTOGRAPHY_ERRORS)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.refused(graphics, x, y, width, height);
    }

    /** Every sprite of {@code renderResultingMap} (its six calls): the three card sprites become kit cards, the locked one the padlock. */
    @WrapOperation(method = "renderResultingMap", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"), require = 6)
    private void void_reclaimer$kitPreview(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        String id = sprite.toString();
        if (VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            if (VanillaKitLayout.mapCardSprite(id)) {
                KitMarks.mapCard(graphics, id, x, y, width, height);
                return;
            }
            if (VanillaKitLayout.LOCKED_SPRITE.equals(id)) {
                KitMarks.padlock(graphics, x, y);
                return;
            }
        }
        original.call(graphics, sprite, x, y, width, height);
    }
}
