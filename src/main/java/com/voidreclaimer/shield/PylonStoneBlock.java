package com.voidreclaimer.shield;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** What a pylon is raised from. Its own block is buried in the base, so a right-click on any stone of the shape reaches it. */
public class PylonStoneBlock extends Block {
    public PylonStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        PylonBlockEntity pylon = Pylons.at(level, pos);
        if (pylon != null && Pylons.feed(pylon, stack, player)) {
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        PylonBlockEntity pylon = Pylons.at(level, pos);
        if (pylon == null) {
            return InteractionResult.PASS;
        }
        if (!Pylons.raiseBy((net.minecraft.server.level.ServerLevel) level, player)) {
            player.displayClientMessage(pylon.readout(), true);
        }
        return InteractionResult.CONSUME;
    }
}
