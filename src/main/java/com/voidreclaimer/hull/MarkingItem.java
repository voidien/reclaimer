package com.voidreclaimer.hull;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** The Marking in the hand: one item for every marking, which goes on as the one its holder picked on the wheel ({@link MarkingChoice}). */
public final class MarkingItem extends BlockItem {
    public MarkingItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** Whether a click of {@code player} uses one: in the main hand, or in the other while the main one is empty. */
    public static boolean held(Player player) {
        ItemStack main = player.getMainHandItem();
        return (main.isEmpty() ? player.getOffhandItem() : main).getItem() instanceof MarkingItem;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.void_reclaimer.marking", MarkingChoice.client().title().copy().withStyle(ChatFormatting.AQUA),
                Component.keybind("key.void_reclaimer.shape_wheel")).withStyle(ChatFormatting.GRAY));
    }
}
