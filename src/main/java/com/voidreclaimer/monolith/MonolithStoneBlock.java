package com.voidreclaimer.monolith;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * What a Data Monolith is raised from. The Monolith's own block ends up buried in the middle of its base, so every stone of the shape stands in
 * for it: a right-click here reaches it, and so do funnels and cables ({@link Monoliths#at}).
 */
public class MonolithStoneBlock extends Block {
    public MonolithStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        MonolithBlockEntity monolith = Monoliths.at(level, pos);
        if (monolith == null) {
            return InteractionResult.PASS;
        }
        monolith.use(player);
        return InteractionResult.CONSUME;
    }
}
