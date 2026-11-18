package com.voidreclaimer.blockwear;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A see-through block that wears ({@link BlockWearStage#STAGE}): the viewport, the deck grating and the hull truss. Placed whole. */
public class WearingTransparent extends TransparentBlock {
    public WearingTransparent(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockWearStage.STAGE);
    }

    /** Earth's weather wears it now and then ({@link BlockWeather}). */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockWeather.randomTick(state, level, pos, random);
    }
}
