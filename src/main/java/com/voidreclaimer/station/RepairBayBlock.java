package com.voidreclaimer.station;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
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
 * The Repair Bay: the controller of a bay. Built on one of the 12 edges of a box whose other edge blocks are Repair Bay Frame, it forms
 * the bay ({@link RepairBayBlockEntity}). Use with empty hands opens its screen ({@link RepairBayMenu}): whether it is formed, and why not,
 * and the vessel it holds.
 */
public class RepairBayBlock extends BaseEntityBlock {
    public static final MapCodec<RepairBayBlock> CODEC = simpleCodec(RepairBayBlock::new);

    public RepairBayBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<RepairBayBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Another bay sharing this block's edge looks again: this one counted as a gap in it, or as its own block. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            RepairBays.changed(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            RepairBays.changed(level, pos);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RepairBayBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.REPAIR_BAY.get(), RepairBayBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof RepairBayBlockEntity bay)) {
            return InteractionResult.PASS;
        }
        // With both hands empty only, so a block held in either hand is still placed against the bay.
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        bay.recheck();
        // Its screen (crash plan PR 11, bay-look); a spectator gets none, and the line in the action bar instead.
        if (player.isSpectator()) {
            player.displayClientMessage(bay.statusLine().withStyle(bay.isFormed() ? ChatFormatting.AQUA : ChatFormatting.RED), true);
        } else {
            player.openMenu(bay);
        }
        return InteractionResult.CONSUME;
    }
}
