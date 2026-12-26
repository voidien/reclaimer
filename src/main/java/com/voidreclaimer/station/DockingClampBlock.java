package com.voidreclaimer.station;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Docking Clamp: its face points at the cell a visiting ship must touch. Powered, it docks what touches it; unpowered,
 * it lets go. Sneak-use does the same by hand. See {@link DockingClampBlockEntity}.
 */
public class DockingClampBlock extends BaseEntityBlock {
    public static final MapCodec<DockingClampBlock> CODEC = simpleCodec(DockingClampBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public DockingClampBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<DockingClampBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** A clamp that goes while it holds a ship lets the ship go: nothing else could, and it would stay part of the station. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        letGoAsItGoes(state, level, pos, newState, movedByPiston);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    static void letGoAsItGoes(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !movedByPiston && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof DockingClampBlockEntity clamp) {
            clamp.releaseAsItGoes(server);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DockingClampBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.DOCKING_CLAMP.get(), DockingClampBlockEntity::serverTick);
    }

    /** A wrench turns round which way fluid and power go between the vessel it holds and its pipes and cables; sneaking, it does nothing here. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return level.getBlockEntity(pos) instanceof DockHolder holder && DockFill.wrenched(held, holder, level, pos, player) ? ItemInteractionResult.sidedSuccess(level.isClientSide())
                : super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return level.getBlockEntity(pos) instanceof DockingClampBlockEntity clamp ? use(clamp, level, player) : InteractionResult.PASS;
    }

    /** A right-click with no item for it: sneaking, it docks or lets go; else, with empty hands, it changes what is done with rocks. */
    static InteractionResult use(DockingClampBlockEntity clamp, Level level, Player player) {
        if (!player.isShiftKeyDown()) {
            // With both hands empty only: this is also called for a main hand holding a block, and when the main hand passes the off hand's
            // block is placed against the clamp; both must still work.
            if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            clamp.setKeepRocks(!clamp.keepsRocks());
            player.displayClientMessage(Component.translatable(clamp.keepsRocks() ? "message.void_reclaimer.clamp.keeps_rocks" : "message.void_reclaimer.clamp.docks_rocks")
                    .withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.CONSUME;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        DockingClampBlockEntity.Status status = clamp.isHolding() || clamp.isHeld() ? clamp.release() : clamp.dock();
        boolean good = status == DockingClampBlockEntity.Status.DOCKED || status == DockingClampBlockEntity.Status.KEPT
                || status == DockingClampBlockEntity.Status.RELEASED;
        player.displayClientMessage(Component.translatable("message.void_reclaimer.clamp." + status.name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(good ? ChatFormatting.AQUA : ChatFormatting.RED), true);
        return InteractionResult.CONSUME;
    }
}
