package com.voidreclaimer.dyson;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.control.ReadoutClick;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Swarm Dish: a half-height dish that takes its share of the Dyson swarm's beamed power as Forge Energy while it sees the sun, and
 * pushes it into the blocks it touches (the owner's answers of 2026-12-06). It opens at Dyson tier 1. Right-click reads it. See
 * {@link SwarmDishBlockEntity}.
 */
public class SwarmDishBlock extends BaseEntityBlock {
    public static final MapCodec<SwarmDishBlock> CODEC = simpleCodec(SwarmDishBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);

    public SwarmDishBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<SwarmDishBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SwarmDishBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.SWARM_DISH.get(), SwarmDishBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SwarmDishBlockEntity panel) {
            player.displayClientMessage(panel.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
