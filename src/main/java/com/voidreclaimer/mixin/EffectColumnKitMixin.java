package com.voidreclaimer.mixin;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The effect column beside an {@code EffectRenderingInventoryScreen} in kit 3 (vanilla's inventory; the creative inventory once its own kit
 * mixin draws it; a mod's screen built on it), only on a screen whose background the kit drew this frame ({@link VanillaKit#drawnBy}): a
 * screen left alone keeps vanilla's boxes and colours. The private {@code renderBackgrounds} (its two box sprites, lines 103 and 105) is
 * cancelled at its head for {@link KitMarks#effectBoxes}, solid kit boxes at the x, step and flag vanilla passes (its {@code isSmall} means
 * wide: 120 px). In the private {@code renderLabels(GuiGraphics, int, int, Iterable)} the effect's name (line 139, white) is drawn in
 * {@link Kit#TEXT} and its time left (line 141, grey) in {@link Kit#DIM}. The icons, the tooltip of a narrow column and a mod effect's own
 * drawing ({@code IClientMobEffectExtensions}) are vanilla's and NeoForge's. It never extends a Screen class; it casts to
 * {@code AbstractContainerScreen} and uses its public getters.
 */
@Mixin(EffectRenderingInventoryScreen.class)
abstract class EffectColumnKitMixin {
    @Inject(method = "renderBackgrounds(Lnet/minecraft/client/gui/GuiGraphics;IILjava/lang/Iterable;Z)V", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$kitBoxes(GuiGraphics graphics, int renderX, int yOffset, Iterable<MobEffectInstance> effects, boolean wide,
            CallbackInfo info) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (!VanillaKit.drawnBy(screen)) {
            return;
        }
        int count = 0;
        for (MobEffectInstance ignored : effects) {
            count++;
        }
        KitMarks.effectBoxes(graphics, renderX, screen.getGuiTop(), yOffset, count, wide);
        info.cancel();
    }

    /** The effect's name (ordinal 0, line 139, vanilla's white): {@link Kit#TEXT} on a kitted screen. */
    @ModifyArg(method = "renderLabels(Lnet/minecraft/client/gui/GuiGraphics;IILjava/lang/Iterable;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I",
            ordinal = 0), index = 4)
    private int void_reclaimer$kitName(int colour) {
        return VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this) ? Kit.TEXT : colour;
    }

    /** The effect's time left (ordinal 1, line 141, vanilla's grey): {@link Kit#DIM} on a kitted screen. */
    @ModifyArg(method = "renderLabels(Lnet/minecraft/client/gui/GuiGraphics;IILjava/lang/Iterable;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I",
            ordinal = 1), index = 4)
    private int void_reclaimer$kitTime(int colour) {
        return VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this) ? Kit.DIM : colour;
    }
}
