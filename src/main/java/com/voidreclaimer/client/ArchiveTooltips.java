package com.voidreclaimer.client;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModTags;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Says under a Data Shard's or a Data Core's name whose memory it holds and what it is for (first-hour pass, 2026-11-21: the first wreck's
 * prize said only "Data Shard", long before a Monolith is raised). Any item in {@code #void_reclaimer:archive_items} gets the lines, a
 * shard ({@code #void_reclaimer:data_shards}) with how many of a kind make a log; the kind's line shows for a kind with words of its own.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ArchiveTooltips {
    /** The line under a shard: how many of one kind a Monolith's archive decodes into a log. */
    public static final String SHARD = "tooltip.void_reclaimer.archive.shard";
    /** The line under a core: a Monolith's archive decodes it into a log alone. */
    public static final String CORE = "tooltip.void_reclaimer.archive.core";

    private ArchiveTooltips() {}

    /** The words for the memory of wrecks of {@code kind}: {@code tooltip.void_reclaimer.relic_kind.<namespace>.<path>}. */
    public static String kindKey(ResourceLocation kind) {
        return "tooltip.void_reclaimer.relic_kind." + kind.getNamespace() + "." + kind.getPath();
    }

    /** The line that says what it is for: a shard's, or a core's. */
    public static String useKey(boolean shard) {
        return shard ? SHARD : CORE;
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onTooltipTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.ARCHIVE_TOOLTIPS_TOOLTIP, framed);
    }

    private static void onTooltipTimed(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModTags.ARCHIVE_ITEMS)) {
            return;
        }
        List<Component> tooltip = event.getToolTip();
        int at = Math.min(1, tooltip.size());
        boolean shard = stack.is(ModTags.DATA_SHARDS);
        tooltip.add(at, Component.translatable(useKey(shard), Config.RELIC_SHARDS_A_LOG.get()).withStyle(ChatFormatting.DARK_GRAY));
        String kind = kindWords(stack.get(ModDataComponents.RELIC_KIND.get()));
        if (kind != null) {
            tooltip.add(at, Component.translatable(kind).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The kind's key, or null for no kind or one with no words (a pack's kind with no lang line). */
    @Nullable
    private static String kindWords(@Nullable ResourceLocation kind) {
        return kind != null && I18n.exists(kindKey(kind)) ? kindKey(kind) : null;
    }
}
