package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Two shelves of bins, for any face, which run on into the next one's; each block has one row of its own. */
public class PartsShelfBlock extends FacePieceBlock implements Stowage {
    public static final MapCodec<PartsShelfBlock> CODEC = simpleCodec(PartsShelfBlock::new);

    public PartsShelfBlock(Properties properties) {
        super(8, properties);
    }

    @Override
    protected MapCodec<PartsShelfBlock> codec() {
        return CODEC;
    }

    @Override
    public int rows() {
        return 1;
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
