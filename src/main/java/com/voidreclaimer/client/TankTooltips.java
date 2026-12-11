package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.TankLines;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Shows what a machine's item kept in its tanks ({@link TankLines}), and a Dust Tank's its dust, under the item's name. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class TankTooltips {
    private TankTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onTooltipTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.TANK_TOOLTIPS_TOOLTIP, framed);
    }

    private static void onTooltipTimed(ItemTooltipEvent event) {
        List<Component> tanks = TankLines.of(event.getItemStack());
        var player = event.getEntity();
        List<Component> dust = player == null ? List.of() : com.voidreclaimer.dust.HeldDustLines.of(event.getItemStack(), player.registryAccess());
        if (tanks.isEmpty() && dust.isEmpty()) {
            return;
        }
        List<Component> lines = new java.util.ArrayList<>(tanks);
        lines.addAll(dust);
        List<Component> tooltip = event.getToolTip();
        tooltip.addAll(Math.min(1, tooltip.size()), lines);
    }
}
