package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.TankLines;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Shows what a machine's item kept in its tanks ({@link TankLines}) under the item's name. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class TankTooltips {
    private TankTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        List<Component> lines = TankLines.of(event.getItemStack());
        if (!lines.isEmpty()) {
            List<Component> tooltip = event.getToolTip();
            tooltip.addAll(Math.min(1, tooltip.size()), lines);
        }
    }
}
