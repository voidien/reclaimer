package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaMarkShapes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CrafterSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's crafter screen in kit 3 ({@link VanillaKit}; the crafter, and a mod's screen built on {@code CrafterScreen}). {@code renderBg}
 * draws its texture in one blit over the whole image; that blit is replaced here, at its own place, by the kit's panel and wells, with a
 * disabled slot left bare, and a result well round the result ({@link KitMarks#crafter}). Vanilla's two sprite marks are drawn by the kit
 * only on a screen it drew this frame ({@link VanillaKit#drawnBy}): a disabled slot's sprite gives way to a thin dim cross on the bare panel
 * ({@link KitMarks#slotOff}), and the redstone glyph to a signal pip at the same 16 px spot, solid green powered and a dim outline unpowered
 * ({@link KitMarks#signal}; row n1203i-da-vkit-crafter-marks). The wrap leaves {@code renderBg} running, so other mods' injections into it
 * still run. It never extends a Screen class; it casts to {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(CrafterScreen.class)
abstract class CrafterScreenKitMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        KitMarks.crafter(graphics, screen, x, y);
    }

    /** A disabled slot, drawn in place of its well while the kit drew the screen: vanilla's sprite gives way to the kit's cross. */
    @Inject(method = "renderDisabledSlot", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$kitSlotOff(GuiGraphics graphics, CrafterSlot slot, CallbackInfo ci) {
        if (VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            KitMarks.slotOff(graphics, slot.x, slot.y);
            ci.cancel();
        }
    }

    /** The redstone mark, drawn after the screen while the kit drew it this frame: the kit's pip at vanilla's spot. */
    @Inject(method = "renderRedstone", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$kitSignal(GuiGraphics graphics, CallbackInfo ci) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (!VanillaKit.drawnBy(screen) || !(screen.getMenu() instanceof CrafterMenu menu)) {
            return;
        }
        KitMarks.signal(graphics, screen.getGuiLeft() + VanillaMarkShapes.CRAFTER_SIGNAL.x(),
                screen.getGuiTop() + VanillaMarkShapes.CRAFTER_SIGNAL.y(), menu.isPowered());
        ci.cancel();
    }
}
