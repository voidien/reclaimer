package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's survival inventory screen in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code InventoryScreen}). In this mod a
 * survival player's inventory key opens the body inventory instead ({@code ClientInventoryController}); this screen still shows where
 * another mod or {@code /vrphoto screen vanilla_inventory} opens it. {@code renderBg} draws its texture in one blit over the whole image
 * (line 117, at {@code leftPos}, which the recipe book moves); that blit is replaced here, at its own place, by {@link KitMarks#inventory}:
 * the panel, the wells, a result well, the model's pane and a static arrow. The player itself
 * ({@code renderEntityInInventoryFollowsMouse}, line 118) still runs, as does the rest of {@code renderBg}, so other mods' injections into it
 * still run. The effect column beside it is {@code EffectColumnKitMixin}'s. It never extends a Screen class; it casts to
 * {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(InventoryScreen.class)
abstract class InventoryScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.inventory(graphics, screen, x, y);
    }
}
