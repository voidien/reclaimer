package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.balance.BlockMass;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * With advanced tooltips on (F3+H), a block item says what its block weighs to Sable's physics ({@link BlockMass}), one grey line just
 * above the item's id, so a builder can balance a ship (the balance view's {@code mass-tooltip}; docs/design/ui.md). No cache: the read
 * is Sable's own per-state lookup, made only while a tooltip shows.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class MassTooltips {
    public static final String KEY = "tooltip.void_reclaimer.block_mass";

    private MassTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onTooltipTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.MASS_TOOLTIPS_TOOLTIP, framed);
    }

    private static void onTooltipTimed(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!event.getFlags().isAdvanced() || !(stack.getItem() instanceof BlockItem item)) {
            return;
        }
        BlockMass.format(BlockMass.of(item.getBlock().defaultBlockState())).ifPresent(mass -> {
            List<Component> tooltip = event.getToolTip();
            tooltip.add(idLine(tooltip, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()),
                    Component.translatable(KEY, mass).withStyle(ChatFormatting.GRAY));
        });
    }

    /** Where the line goes: just above the advanced tooltip's id line, or at the end when there is none. */
    static int idLine(List<Component> tooltip, String id) {
        for (int i = tooltip.size() - 1; i >= 0; i--) {
            if (tooltip.get(i).getString().equals(id)) {
                return i;
            }
        }
        return tooltip.size();
    }
}
