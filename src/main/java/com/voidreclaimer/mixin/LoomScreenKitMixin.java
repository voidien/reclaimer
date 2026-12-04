package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's loom screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code LoomScreen}). {@code renderBg} draws its texture
 * in one blit over the whole image (vanilla's line 98); that blit is replaced here, at its own place, by the kit's panel, wells, result
 * well, the pattern list's pane, the scroll strip's track and the banner preview's pane ({@link KitMarks#loom}). Every sprite
 * {@code renderBg} draws after it goes through one wrap and is told apart by its id: the three opaque ghost sprites over the empty
 * banner, dye and pattern slots become dim code-drawn glyphs ({@link KitMarks#loomGhost}), the scroll thumb a kit thumb at its own
 * place, cyan while it is dragged ({@link KitMarks#listThumb}), the error over the result (a banner with six layers) the refused mark
 * ({@link KitMarks#refused}), and each 14 x 14 pattern cell a kit cell ({@link KitMarks#listCell}). The banners vanilla draws between them
 * (the preview and each cell's pattern) are its own, through its buffers with flat-item lighting; the kit's draws between them are plain
 * fills. Each only on a screen the kit drew this frame and only for vanilla's sprite ids. A texture other than vanilla's keeps its art: the
 * original blit runs and {@link VanillaKit#decline} says why. It never extends a Screen class; it casts to {@code AbstractContainerScreen}
 * and uses its public getters.
 */
@Mixin(LoomScreen.class)
abstract class LoomScreenKitMixin {
    @Shadow
    private boolean scrolling;

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.LOOM_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.loom(graphics, screen, x, y);
    }

    /**
     * Every sprite of {@code renderBg} (its six calls: the three ghosts, the thumb, the error and the pattern cells), by vanilla's ids; any
     * other id keeps its art.
     */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"), require = 6)
    private void void_reclaimer$kitSprites(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        if (!VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        String id = sprite.toString();
        int look = VanillaKitLayout.cellLook(id);
        if (look >= 0) {
            KitMarks.listCell(graphics, x, y, width, height, look);
            return;
        }
        int live = VanillaKitLayout.thumbLive(id);
        if (live >= 0) {
            boolean held = live == 1 && this.scrolling && VanillaKit.leftButtonDown();
            KitMarks.listThumb(graphics, x, y, width, height, live == 1, held);
            return;
        }
        switch (id) {
            case VanillaKitLayout.LOOM_BANNER_GHOST, VanillaKitLayout.LOOM_DYE_GHOST, VanillaKitLayout.LOOM_PATTERN_GHOST ->
                    KitMarks.loomGhost(graphics, id, x, y);
            case VanillaKitLayout.LOOM_ERROR -> KitMarks.refused(graphics, x, y, width, height);
            default -> original.call(graphics, sprite, x, y, width, height);
        }
    }
}
