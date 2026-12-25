package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A locker for a crew member's things: two rows. One on another is a tall one, and each half has its own. */
public class CrewLockerBlock extends FloorPieceBlock implements Stowage {
    public static final MapCodec<CrewLockerBlock> CODEC = simpleCodec(CrewLockerBlock::new);

    public CrewLockerBlock(Properties properties) {
        super(11, 16, properties);
    }

    @Override
    protected MapCodec<CrewLockerBlock> codec() {
        return CODEC;
    }

    @Override
    public int rows() {
        return 2;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return Stowage.open(level, pos, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        Stowage.spill(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return Stowage.fullness(level.getBlockEntity(pos));
    }
}
