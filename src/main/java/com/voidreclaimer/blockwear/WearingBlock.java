package com.voidreclaimer.blockwear;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A full block that wears ({@link BlockWearStage#STAGE}): the hull plating's blocks and the gondola hull. Placed whole. */
public class WearingBlock extends Block {
    public WearingBlock(Properties properties) {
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
    protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
            net.minecraft.util.RandomSource random) {
        BlockWeather.randomTick(state, level, pos, random);
    }
}
