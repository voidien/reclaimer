package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A strapped freight crate: one row, alike from every side. */
public class CargoCrateBlock extends Block implements Stowage {
    public static final MapCodec<CargoCrateBlock> CODEC = simpleCodec(CargoCrateBlock::new);

    public CargoCrateBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<CargoCrateBlock> codec() {
        return CODEC;
    }

    @Override
    public int rows() {
        return 3;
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
