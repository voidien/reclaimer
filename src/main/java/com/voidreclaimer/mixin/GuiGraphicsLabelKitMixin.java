package com.voidreclaimer.mixin;

import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The label funnel of vanilla's container screens in kit 3 ({@link VanillaKit}): while a kitted screen draws its labels
 * ({@link VanillaKit#lightLabels()}), every string it draws has its colour passed through {@link VanillaKitLayout#labelColour}, so vanilla's
 * dark grey reads on the dark panel and a mod subclass's own labels are lifted too. Both float overloads are the ones every other
 * {@code drawString} and {@code drawCenteredString} overload of {@code GuiGraphics} reaches; one injector each, so each must apply
 * ({@code defaultRequire} 1). At any other time a string costs one static boolean test. One mixin class, one target, not a screen.
 */
@Mixin(GuiGraphics.class)
abstract class GuiGraphicsLabelKitMixin {
    @ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;FFIZ)I", at = @At("HEAD"), argsOnly = true)
    private int void_reclaimer$kitLabelString(int colour) {
        return VanillaKit.lightLabels() ? VanillaKitLayout.labelColour(colour) : colour;
    }

    @ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;FFIZ)I", at = @At("HEAD"),
            argsOnly = true)
    private int void_reclaimer$kitLabelSequence(int colour) {
        return VanillaKit.lightLabels() ? VanillaKitLayout.labelColour(colour) : colour;
    }
}
