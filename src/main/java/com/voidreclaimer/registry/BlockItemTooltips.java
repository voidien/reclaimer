package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The line a block item shows under its name: {@code block.void_reclaimer.<name>.tooltip}, gray, shown only when the language has it.
 * A plain item says what it is for through {@link DescribedItem}; a block item cannot, because the 90-odd of ours are registered with
 * {@code registerSimpleBlockItem} and a {@code BlockItem} takes its description id from its block, so this reads the same key
 * family from the hover event instead. It is common code on purpose: {@code ItemStack.getTooltipLines} posts the event on either side,
 * so a GameTest sees the line as a player does.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlockItemTooltips {
    private BlockItemTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onTooltipTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.BLOCK_ITEM_TOOLTIPS_TOOLTIP, framed);
    }

    private static void onTooltipTimed(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> tooltip = event.getToolTip();
        line(stack.getItem() instanceof BlockItem, stack.getItem().getDescriptionId(), tooltip, key -> Language.getInstance().has(key))
                .ifPresent(line -> tooltip.add(Math.min(1, tooltip.size()), line));
    }

    /**
     * The line to add for an item named {@code descriptionId}: none unless it is a block item, none when the language lacks the key, and
     * none when {@code shown} already holds that key, so a block item that came to say it itself is not told twice.
     */
    static Optional<Component> line(boolean blockItem, String descriptionId, List<Component> shown, Predicate<String> has) {
        if (!blockItem) {
            return Optional.empty();
        }
        String key = DescribedItem.key(descriptionId);
        for (Component line : shown) {
            if (line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key)) {
                return Optional.empty();
            }
        }
        return DescribedItem.line(descriptionId, has);
    }
}
