package com.voidreclaimer.relic;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A wreck's memory, still in its housing. It has no item of its own: what comes out of it is a Data Core, and only the Salvage Tool takes one whole. */
public class RelicCoreBlock extends BaseEntityBlock {
    public static final MapCodec<RelicCoreBlock> CODEC = simpleCodec(RelicCoreBlock::new);

    public RelicCoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RelicCoreBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
