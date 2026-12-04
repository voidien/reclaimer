package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's villager trade screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code MerchantScreen}, a wandering trader's
 * among them). {@code renderBg} draws its texture in one blit over the whole 276 x 166 image (vanilla's line 116); that blit is replaced
 * here, at its own place, by the kit's panel, wells, result well, the trade list's pane, the scroll strip's track and the big arrow
 * ({@link KitMarks#merchant}). Every sprite the screen draws after it gives way to a kit mark at the call's own place, read by id
 * ({@link VanillaKitLayout#merchantColour}, {@link VanillaKitLayout#thumbLive}): the sold-out cross over the arrow ({@code renderBg}, line
 * 126), the level bar's track, filled part and part to come ({@code renderProgressBar}, lines 135, 141, 145), the thumb
 * ({@code renderScroller}, lines 162 and 164: cyan while dragged, by vanilla's own {@code isDragging} with the left button down), each row's
 * small arrow ({@code renderButtonArrows}, lines 241 and 243) and the stroke through a discounted price ({@code renderAndDecorateCostA},
 * line 261). Each only on a screen the kit drew this frame and only for vanilla's ids; a texture other than vanilla's keeps its art (the
 * original blit runs and {@link VanillaKit#decline} says why). The trade buttons' faces are {@code TradeOfferButtonKitMixin}'s. It never
 * extends a Screen class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(MerchantScreen.class)
abstract class MerchantScreenKitMixin {
    @Shadow
    private boolean isDragging;

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIFFIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int blitOffset, float u, float v,
            int width, int height, int textureWidth, int textureHeight, Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.MERCHANT_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, blitOffset, u, v, width, height, textureWidth, textureHeight);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, blitOffset, u, v, width, height, textureWidth, textureHeight);
            return;
        }
        KitMarks.merchant(graphics, screen, x, y);
    }

    /** {@code renderBg}'s one sprite (vanilla's line 126): the cross over the arrow while the chosen trade is sold out. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V", ordinal = 0))
    private void void_reclaimer$kitSoldOut(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int blitOffset, int width, int height,
            Operation<Void> original) {
        if (!VanillaKitLayout.MERCHANT_OUT_OF_STOCK.equals(sprite.toString()) || !kitted()) {
            original.call(graphics, sprite, x, y, blitOffset, width, height);
            return;
        }
        KitMarks.refused(graphics, x, y, width, height);
    }

    /** {@code renderProgressBar}'s track (vanilla's line 135), 102 x 5. */
    @WrapOperation(method = "renderProgressBar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V", ordinal = 0))
    private void void_reclaimer$kitLevelTrack(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int blitOffset, int width,
            int height, Operation<Void> original) {
        int colour = VanillaKitLayout.merchantColour(sprite.toString());
        if (colour == 0 || !kitted()) {
            original.call(graphics, sprite, x, y, blitOffset, width, height);
            return;
        }
        KitMarks.merchantMark(graphics, x, y, width, height, colour);
    }

    /** {@code renderProgressBar}'s filled part (line 141, ordinal 0) and the part the trade in the wells would add (line 145, ordinal 1). */
    @WrapOperation(method = "renderProgressBar", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIIII)V",
                    ordinal = 0),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIIII)V",
                    ordinal = 1)}, require = 2)
    private void void_reclaimer$kitLevelFill(GuiGraphics graphics, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
            int x, int y, int blitOffset, int width, int height, Operation<Void> original) {
        int colour = VanillaKitLayout.merchantColour(sprite.toString());
        if (colour == 0 || !kitted()) {
            original.call(graphics, sprite, textureWidth, textureHeight, u, v, x, y, blitOffset, width, height);
            return;
        }
        KitMarks.merchantMark(graphics, x, y, width, height, colour);
    }

    /** {@code renderScroller}'s thumb: live (line 162, ordinal 0) or disabled (line 164, ordinal 1), vanilla's 6 x 27. */
    @WrapOperation(method = "renderScroller", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V",
                    ordinal = 0),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V",
                    ordinal = 1)}, require = 2)
    private void void_reclaimer$kitThumb(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int blitOffset, int width, int height,
            Operation<Void> original) {
        String id = sprite.toString();
        int live = VanillaKitLayout.thumbLive(id);
        if (live < 0 || !VanillaKitLayout.MERCHANT_SPRITES.contains(id) || !kitted()) {
            original.call(graphics, sprite, x, y, blitOffset, width, height);
            return;
        }
        KitMarks.merchantThumb(graphics, x, y, live == 1, live == 1 && this.isDragging && VanillaKit.leftButtonDown());
    }

    /** {@code renderButtonArrows}' row arrow: sold out (line 241, ordinal 0) or not (line 243, ordinal 1), vanilla's 10 x 9. */
    @WrapOperation(method = "renderButtonArrows", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V",
                    ordinal = 0),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V",
                    ordinal = 1)}, require = 2)
    private void void_reclaimer$kitRowArrow(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int blitOffset, int width, int height,
            Operation<Void> original) {
        String id = sprite.toString();
        boolean arrow = VanillaKitLayout.MERCHANT_TRADE_ARROW.equals(id) || VanillaKitLayout.MERCHANT_TRADE_ARROW_OUT.equals(id);
        if (!arrow || !kitted()) {
            original.call(graphics, sprite, x, y, blitOffset, width, height);
            return;
        }
        KitMarks.tradeArrow(graphics, x, y, VanillaKitLayout.merchantColour(id));
    }

    /** {@code renderAndDecorateCostA}'s stroke through a discounted price (line 261), vanilla's 9 x 2 over the old count. */
    @WrapOperation(method = "renderAndDecorateCostA", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V", ordinal = 0))
    private void void_reclaimer$kitDiscount(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int blitOffset, int width, int height,
            Operation<Void> original) {
        if (!VanillaKitLayout.MERCHANT_DISCOUNT.equals(sprite.toString()) || !kitted()) {
            original.call(graphics, sprite, x, y, blitOffset, width, height);
            return;
        }
        KitMarks.merchantMark(graphics, x, y, width, height, VanillaKitLayout.merchantColour(sprite.toString()));
    }

    /** Whether the kit drew this screen's background this frame, so its other sprites take the kit's look. */
    private boolean kitted() {
        return VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this);
    }
}
