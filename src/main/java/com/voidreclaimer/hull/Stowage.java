package com.voidreclaimer.hull;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A piece of a room or a hold that stores items: a right-click opens it, a hopper, a pipe and a computer reach it, and broken it drops what
 * it holds. They are a Crew Locker, a Medicine Cabinet, a Parts Shelf and a Cargo Crate; what they hold is in {@link StowageBlockEntity}.
 */
public interface Stowage extends EntityBlock {
    /** How many rows of nine slots it has, 1 to 6: the game's own chest screens. */
    int rows();

    @Override
    default BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StowageBlockEntity(pos, state);
    }

    /** What a right-click with nothing to do of its own does. */
    static InteractionResult open(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StowageBlockEntity stowage) {
            player.openMenu(stowage);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** As the block goes, before its block entity does: what it holds drops. */
    static void spill(BlockState state, Level level, BlockPos pos, BlockState newState) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StowageBlockEntity stowage) {
                stowage.dropKept(level);
            }
            Containers.dropContentsOnDestroy(state, newState, level, pos);
        }
    }

    /** What a comparator reads: how full it is, as of a chest. */
    static int fullness(@Nullable BlockEntity entity) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(entity);
    }
}
