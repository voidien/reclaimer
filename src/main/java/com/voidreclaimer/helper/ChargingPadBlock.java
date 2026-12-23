package com.voidreclaimer.helper;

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

/** A Charging Pad: charges Helper Drones nearby while it has power, for a base the sun can't reach. Right-click reads it. See {@link ChargingPadBlockEntity}. */
public class ChargingPadBlock extends BaseEntityBlock {
    public static final MapCodec<ChargingPadBlock> CODEC = simpleCodec(ChargingPadBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);

    public ChargingPadBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<ChargingPadBlock> codec() {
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

    /**
     * Remembers the player who placed it: a computer at the pad gives jobs only to their drones (the owner's answer of 2026-11-14, "a per-owner
     * rule"). A fake player (a deployer's, a machine's) is no one, so what it places has no owner.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer)
                && level.getBlockEntity(pos) instanceof ChargingPadBlockEntity pad) {
            pad.setOwner(player.getUUID());
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChargingPadBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.CHARGING_PAD.get(), ChargingPadBlockEntity::serverTick);
    }

    /** A watch drone's pad gives a redstone signal while there is something to tell (the watch drone, PR 3, 2026-11-19). */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.core.Direction direction) {
        return level.getBlockEntity(pos) instanceof ChargingPadBlockEntity pad ? pad.watchSignal() : 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ChargingPadBlockEntity pad) {
            player.displayClientMessage(pad.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
