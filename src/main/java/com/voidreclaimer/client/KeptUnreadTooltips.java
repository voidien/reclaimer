package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.SavedStacks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Says under a broken block's item how many stacks it carries that the block kept and could not read (the {@code kept_unread} component, L134). */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class KeptUnreadTooltips {
    private KeptUnreadTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        int carried = SavedStacks.carriedUnread(event.getItemStack());
        if (carried > 0) {
            List<Component> tooltip = event.getToolTip();
            tooltip.add(Math.min(1, tooltip.size()), Component.translatable("tooltip.void_reclaimer.kept_unread", carried).withStyle(ChatFormatting.GRAY));
        }
    }
}
