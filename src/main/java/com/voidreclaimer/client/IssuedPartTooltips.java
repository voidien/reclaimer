package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.IssuedParts;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Says under a part's name that it came with a new body and a wreck won't keep it ({@link IssuedParts}). */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class IssuedPartTooltips {
    private IssuedPartTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onTooltipTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.ISSUED_PART_TOOLTIPS_TOOLTIP, framed);
    }

    private static void onTooltipTimed(ItemTooltipEvent event) {
        if (IssuedParts.issued(event.getItemStack())) {
            List<Component> tooltip = event.getToolTip();
            tooltip.add(Math.min(1, tooltip.size()), IssuedParts.tooltip(event.getItemStack(), event.getEntity()));
        }
    }
}
