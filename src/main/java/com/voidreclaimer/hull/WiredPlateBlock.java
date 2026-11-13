package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A hull plate with a wire in it (i007): Forge Energy put into it from any side runs on through the plates it touches and into whatever
 * touches them that takes power (a Hull Lamp, a Relay, a battery), so one cable lights a whole ship. Right-click reads it. See
 * {@link WiredPlateBlockEntity}.
 */
public class WiredPlateBlock extends BaseEntityBlock {
    public static final MapCodec<WiredPlateBlock> CODEC = simpleCodec(WiredPlateBlock::new);

    public WiredPlateBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends WiredPlateBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WiredPlateBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.WIRED_PLATE.get(), WiredPlateBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WiredPlateBlockEntity plate) {
            player.displayClientMessage(plate.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
