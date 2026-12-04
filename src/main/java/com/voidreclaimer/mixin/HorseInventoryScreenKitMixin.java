package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's horse, donkey, mule and llama screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code HorseInventoryScreen}).
 * {@code renderBg} draws its texture in one blit over the whole image (line 44); that blit is replaced here, at its own place, by the kit's
 * panel, a well at every shown slot, the preview's pane and, while the animal carries a chest, the chest's pane ({@link KitMarks#horse}). The
 * chest's slot sprite (line 46) then draws nothing, the wells standing there already, and the saddle's, the llama's carpet's and the horse
 * armour's slot sprites (lines 50, 55 and 57) become {@code Kit.DIM} hints over their empty wells ({@link KitMarks#horseHint}), each on a
 * screen the kit drew this frame and only for vanilla's sprite ids. A texture other than vanilla's keeps its art: the original blit runs and
 * {@link VanillaKit#decline} says why. The animal itself ({@code InventoryScreen.renderEntityInInventoryFollowsMouse}) still runs, as does
 * the rest of {@code renderBg}, so other mods' injections into it still run. It never extends a Screen class; it casts to
 * {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(HorseInventoryScreen.class)
abstract class HorseInventoryScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.HORSE_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.horse(graphics, screen, x, y);
    }

    /** The chest's slot grid (line 46, drawn only while the animal carries a chest): nothing on a kitted screen, whose wells stand there. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V", ordinal = 0))
    private void void_reclaimer$kitChestSlots(GuiGraphics graphics, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
            int x, int y, int width, int height, Operation<Void> original) {
        if (VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this) && VanillaKitLayout.HORSE_CHEST_SLOTS.equals(sprite.toString())) {
            return;
        }
        original.call(graphics, sprite, textureWidth, textureHeight, u, v, x, y, width, height);
    }

    /** The saddle's, the llama's carpet's and the horse armour's slot sprites (lines 50, 55 and 57, ordinals 0 to 2): the kit's hints. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"), require = 3)
    private void void_reclaimer$kitHints(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        String id = sprite.toString();
        if (VanillaKit.drawnBy(screen) && VanillaKitLayout.HORSE_HINTS.contains(id)) {
            KitMarks.horseHint(graphics, screen, id, x, y);
            return;
        }
        original.call(graphics, sprite, x, y, width, height);
    }
}
