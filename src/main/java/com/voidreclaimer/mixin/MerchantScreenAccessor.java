package com.voidreclaimer.mixin;

import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The villager trade screen's chosen trade ({@code shopItem}, private) and how far its list is scrolled ({@code scrollOff},
 * package-private), for {@code TradeOfferButtonKitMixin}: a trade button is drawn chosen in kit 3 when its row shows the chosen trade.
 */
@Mixin(MerchantScreen.class)
public interface MerchantScreenAccessor {
    @Accessor("shopItem")
    int void_reclaimer$shopItem();

    @Accessor("scrollOff")
    int void_reclaimer$scrollOff();
}
