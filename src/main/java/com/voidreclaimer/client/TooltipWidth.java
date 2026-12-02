package com.voidreclaimer.client;

import com.mojang.datafixers.util.Either;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.List;
import java.util.ListIterator;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

/**
 * Wraps the gray line under one of our items' names ({@code block.void_reclaimer.<name>.tooltip} or {@code item...}, see
 * {@code BlockItemTooltips} and {@code DescribedItem}) at one fixed width (the owner's answer of 2026-11-23, row
 * {@code n1123n-tooltip-width}). The game wraps a tooltip only where the window ends, so a line of 110 to 165 characters made a box
 * 850 pixels wide from a slot on the left, across JEI's list, and a different box from each slot. Only our own line is split: the name
 * and every other mod's lines stay as they came.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class TooltipWidth {
    /** The widest our line is drawn, in GUI pixels: the width Create wraps its own descriptions at, a third of a 1280-wide window at GUI scale 2. */
    public static final int WIDTH = 200;

    private TooltipWidth() {}

    /** Whether {@code key} is the description line of one of our items or blocks. */
    static boolean ours(String key) {
        return key.endsWith(".tooltip")
                && (key.startsWith("block." + VoidReclaimer.MOD_ID + ".") || key.startsWith("item." + VoidReclaimer.MOD_ID + "."));
    }

    /** Puts what {@code split} makes of each line that {@code ours} names in that line's place, in order; the other lines stay. */
    static <T> void wrap(List<T> lines, Predicate<T> ours, Function<T, List<T>> split) {
        for (ListIterator<T> each = lines.listIterator(); each.hasNext();) {
            T line = each.next();
            if (ours.test(line)) {
                each.remove();
                split.apply(line).forEach(each::add);
            }
        }
    }

    @SubscribeEvent
    static void onGather(RenderTooltipEvent.GatherComponents event) {
        long started = FrameCost.start();
        gather(event);
        FrameCost.end(FrameCost.TOOLTIP_WIDTH, started);
    }

    private static void gather(RenderTooltipEvent.GatherComponents event) {
        var font = Minecraft.getInstance().font;
        TooltipWidth.<Either<FormattedText, TooltipComponent>>wrap(event.getTooltipElements(),
                element -> element.left().filter(text -> text instanceof Component line
                        && line.getContents() instanceof TranslatableContents words && ours(words.getKey())).isPresent(),
                element -> font.getSplitter().splitLines(element.left().orElseThrow(), WIDTH, Style.EMPTY).stream()
                        .map(Either::<FormattedText, TooltipComponent>left).toList());
    }
}
