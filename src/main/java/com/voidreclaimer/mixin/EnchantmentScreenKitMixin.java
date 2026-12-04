package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.ThinLook;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Vanilla's enchanting table screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code EnchantmentScreen} that keeps its
 * {@code renderBg}). {@code renderBg} draws its texture in one blit over the whole image, centred; that blit is replaced here, at its own
 * place, by the kit's panel and wells, a pane behind the book and a pane round the options ({@link KitMarks#enchanting}); the book itself
 * ({@code renderBook}) is left alone and drawn over it. A texture other than vanilla's keeps its art: the original blit runs and
 * {@link VanillaKit#decline} says why. On a screen the kit drew this frame, each of {@code renderBg}'s six sprite calls (all of one
 * descriptor) gives way by its id: an option row to a kit row ({@link KitMarks#enchantingRow}: at rest, lit under the mouse, or inactive) and
 * a level sprite to a kit level chip with one to three pips ({@link KitMarks#levelChip}), each at the call's own place, so the rows keep
 * vanilla's click rects. The options' text keeps vanilla's words and order (no call is added or skipped, so {@code getRandomName} runs as
 * often as ever); only its colours change ({@link VanillaKitLayout#enchantingColour}). It never extends a Screen class; it casts to
 * {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(EnchantmentScreen.class)
abstract class EnchantmentScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.ENCHANTING_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.enchanting(graphics, screen, x, y);
    }

    /** The option rows and level sprites, every one of the six calls: the kit's row or chip for vanilla's own ids on a kitted screen. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void void_reclaimer$kitOption(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        if (VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            String id = sprite.toString();
            ThinLook row = VanillaKitLayout.enchantingRow(id);
            if (row != null) {
                KitMarks.enchantingRow(graphics, x, y, width, height, row);
                return;
            }
            int pips = VanillaKitLayout.enchantingPips(id);
            if (pips > 0) {
                KitMarks.levelChip(graphics, x, y, pips, VanillaKitLayout.ENCHANTING_LEVELS.contains(id));
                return;
            }
        }
        original.call(graphics, sprite, x, y, width, height);
    }

    /** The options' glyphs, both calls (one the player cannot take, one they can): kit colours on a kitted screen. */
    @ModifyArg(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawWordWrap(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/FormattedText;IIII)V"),
            index = 5)
    private int void_reclaimer$kitGlyphs(int colour) {
        return void_reclaimer$kitColour(colour);
    }

    /** Each option's cost: kit colours on a kitted screen. */
    @ModifyArg(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)I"), index = 4)
    private int void_reclaimer$kitCost(int colour) {
        return void_reclaimer$kitColour(colour);
    }

    private int void_reclaimer$kitColour(int colour) {
        return VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this) ? VanillaKitLayout.enchantingColour(colour) : colour;
    }
}
