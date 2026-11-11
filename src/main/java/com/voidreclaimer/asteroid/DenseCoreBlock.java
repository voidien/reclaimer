package com.voidreclaimer.asteroid;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Dense Core at the middle of each big asteroid (the owner's answer of 2026-11-10): the heavy heart a rock's own gravity hangs on
 * ({@code space.NaturalFields} ends a rock's pull once the block at its middle is gone). Mined and placed anywhere, it makes a small
 * field of its own for nothing ({@link DenseCoreBlockEntity}). It has no settings and no state.
 */
public class DenseCoreBlock extends Block implements EntityBlock {
    public DenseCoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.void_reclaimer.dense_core").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DenseCoreBlockEntity(pos, state);
    }
}
