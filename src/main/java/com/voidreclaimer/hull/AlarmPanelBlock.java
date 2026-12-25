package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * An Alarm Panel: a hand on it sounds the alarm of the vessel it is aboard, or silences it whatever set it off, and while the alarm sounds it gives a
 * redstone signal as a lever does, so it can shut the hatches too ({@link AlarmPanelBlockEntity}). Off a vessel it is a lever and no more.
 */
public class AlarmPanelBlock extends FacePieceBlock implements EntityBlock {
    public static final MapCodec<AlarmPanelBlock> PANEL_CODEC = simpleCodec(AlarmPanelBlock::new);
    /** Whether the alarm sounds: its lamp is lit and its signal on. */
    public static final BooleanProperty SOUNDING = BooleanProperty.create("sounding");

    public AlarmPanelBlock(Properties properties) {
        super(3, properties);
        registerDefaultState(defaultBlockState().setValue(SOUNDING, false));
    }

    @Override
    protected MapCodec<? extends AlarmPanelBlock> codec() {
        return PANEL_CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SOUNDING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AlarmPanelBlockEntity panel) {
            player.displayClientMessage(panel.press(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(SOUNDING) ? 15 : 0;
    }

    /** Through the block it is on, as a lever. */
    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(FACING) == side ? getSignal(state, level, pos, side) : 0;
    }

    /** Tells the neighbours of the panel and of the block it is on that its signal changed. */
    static void tellNeighbours(Level level, BlockPos pos, BlockState state) {
        level.updateNeighborsAt(pos, state.getBlock());
        level.updateNeighborsAt(pos.relative(state.getValue(FACING).getOpposite()), state.getBlock());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!moving && !state.is(now.getBlock()) && state.getValue(SOUNDING)) {
            tellNeighbours(level, pos, state);
        }
        super.onRemove(state, level, pos, now, moving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AlarmPanelBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != ModBlockEntities.ALARM_PANEL.get() ? null : (at, pos, now, entity) -> ((AlarmPanelBlockEntity) entity).tick();
    }
}
