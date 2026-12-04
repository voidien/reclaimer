package com.voidreclaimer.mixin;

import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.ThinLook;
import com.voidreclaimer.client.screen.VanillaKit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.CommonComponents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * The villager trade screen's trade buttons in kit 3: each of the seven rows is a {@code TradeOfferButton}, a package-private inner class
 * named here by its binary name, which declares no {@code renderWidget} of its own, so it draws vanilla's button sprite through
 * {@code AbstractButton}'s. This mixin adds that override: while the kit drew its screen's background this frame ({@link VanillaKit#drawnBy}
 * of the outer screen, javac's {@code this$0}; widgets draw after {@code renderBg}), the face is a kit 3 thin control
 * ({@link KitMarks#tradeButton}): {@link ThinLook#CHOSEN} for the row that shows the chosen trade (vanilla's {@code shopItem} against this
 * row's index plus {@code scrollOff}, through {@link MerchantScreenAccessor}), {@link ThinLook#LIT} under the mouse or the keyboard's
 * focus. The button's message is empty, so nothing else is lost; the trade's items and arrow are drawn on it after, by the screen. Any
 * other time vanilla's own drawing runs.
 */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.MerchantScreen$TradeOfferButton")
abstract class TradeOfferButtonKitMixin extends Button {
    @Shadow
    @Final
    int index;

    @Shadow
    @Final
    MerchantScreen this$0;

    private TradeOfferButtonKitMixin() {
        super(0, 0, 0, 0, CommonComponents.EMPTY, button -> {}, DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!VanillaKit.drawnBy(this$0)) {
            super.renderWidget(graphics, mouseX, mouseY, partialTick);
            return;
        }
        MerchantScreenAccessor screen = (MerchantScreenAccessor) this$0;
        boolean chosen = screen.void_reclaimer$shopItem() == index + screen.void_reclaimer$scrollOff();
        KitMarks.tradeButton(graphics, getX(), getY(), getWidth(), getHeight(), ThinLook.of(active, chosen, isHoveredOrFocused()));
    }
}
