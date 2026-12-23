package com.voidreclaimer.dust;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * A bucket of dust poured into the world by an open Create pipe end (the owner's answer of 2026-12-21, n1221h-fluid-blocks-which: all
 * eight fluids get a world block, dust included): one still block, 10 dust of the kind its block entity keeps, drawn by the fluid renderer
 * in that kind's colour. It never spreads or falls, in deep space or on Earth (dust is a powder held where it was let out), and an open pipe
 * end facing it or a hose pulley over it drains it back with its kind ({@link DustPour}, {@link DustHose}). As water's block: no collision, no drop, anything placed replaces it. Dust
 * has no bucket, so a bucket neither pours nor takes one.
 */
public class DustPoolBlock extends BaseEntityBlock {
    public static final MapCodec<DustPoolBlock> CODEC = simpleCodec(DustPoolBlock::new);

    public DustPoolBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return DustFluid.SOURCE.get().defaultFluidState();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DustPoolBlockEntity(pos, state);
    }
}
