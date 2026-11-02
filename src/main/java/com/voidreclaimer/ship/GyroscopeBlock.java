package com.voidreclaimer.ship;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The Reaction Wheel Gyroscope placed. See {@link GyroscopeBlockEntity}. */
public class GyroscopeBlock extends BaseEntityBlock {
    public static final MapCodec<GyroscopeBlock> CODEC = simpleCodec(GyroscopeBlock::new);

    public GyroscopeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<GyroscopeBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GyroscopeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.GYROSCOPE.get(), GyroscopeBlockEntity::serverTick);
    }
}
