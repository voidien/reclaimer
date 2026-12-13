package com.voidreclaimer.link;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The Uplink Seat: where a player leaves the main body to run a shell. See {@link UplinkSeatBlockEntity}. */
public class UplinkSeatBlock extends BaseEntityBlock {
    public static final MapCodec<UplinkSeatBlock> CODEC = simpleCodec(UplinkSeatBlock::new);

    public UplinkSeatBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<UplinkSeatBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new UplinkSeatBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.UPLINK_SEAT.get(), UplinkSeatBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (IonShields.isUpgrade(stack) && level.getBlockEntity(pos) instanceof IonShieldable block) {
            if (!level.isClientSide()) {
                IonShields.fit(player, stack, block);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /**
     * A seat that goes ends the main body's charge, from that moment (the default of 2026-11-12, i116); the link itself stays. It drops its
     * ion shields, as a container drops its contents ({@link IonShields#dropAsItGoes}). A change of state of the same block is not the seat going.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel && level.getBlockEntity(pos) instanceof UplinkSeatBlockEntity seat) {
            seat.lost();
            // Whoever is away linked from it is told at their login, unless it is found again (a ship's move). Also with someone online
            // linked from it: a seat whose player is away looks free, so another can link from it meanwhile; one online has no line.
            SeatsAway.seatGone(level.getServer(), seat.id());
            IonShields.dropAsItGoes(level, pos, seat, "An Uplink Seat");
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof UplinkSeatBlockEntity seat) {
            seat.showPicker(server);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
