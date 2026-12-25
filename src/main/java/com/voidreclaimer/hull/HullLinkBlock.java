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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Hull Redstone Link: Create's Redstone Link as a flat plate for a hull. It is on Create's own network, so it talks to Create's links and Linked
 * Controllers by the same two items ({@link HullLinkBlockEntity}). An empty hand beside the slots switches it between sending and receiving; sneaking, it keeps the link to its own vessel.
 */
public class HullLinkBlock extends FacePieceBlock implements EntityBlock {
    public static final MapCodec<HullLinkBlock> LINK_CODEC = simpleCodec(HullLinkBlock::new);
    /** How far it stands off its face, in sixteenths. */
    static final int HEIGHT = 2;
    /** Whether it receives, and gives its signal out; else it sends. */
    public static final BooleanProperty RECEIVER = BooleanProperty.create("receiver");
    /** Whether it sends or gives any signal now: its light is on. */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public HullLinkBlock(Properties properties) {
        super(HEIGHT, properties);
        registerDefaultState(defaultBlockState().setValue(RECEIVER, false).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends HullLinkBlock> codec() {
        return LINK_CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RECEIVER, POWERED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HullLinkBlockEntity link) {
            player.displayClientMessage(player.isSecondaryUseActive() ? link.keep() : link.press(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, neighbour, from, moving);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HullLinkBlockEntity link) {
            link.lookAgain();
        }
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return state.getValue(RECEIVER);
    }

    /** Redstone wire runs up to it, whether it sends or receives. */
    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction side) {
        return side != null;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(RECEIVER) && level.getBlockEntity(pos) instanceof HullLinkBlockEntity link ? link.strength() : 0;
    }

    /** Through the block it is on, as a lever. */
    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(FACING) == side ? getSignal(state, level, pos, side) : 0;
    }

    /** Tells the neighbours of the link and of the block it is on that its signal changed. */
    static void tellNeighbours(Level level, BlockPos pos, BlockState state) {
        level.updateNeighborsAt(pos, state.getBlock());
        level.updateNeighborsAt(pos.relative(state.getValue(FACING).getOpposite()), state.getBlock());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        if (!moving && !state.is(now.getBlock()) && state.getValue(RECEIVER) && state.getValue(POWERED)) {
            tellNeighbours(level, pos, state);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HullLinkBlockEntity(pos, state);
    }

    /** On the client too: Create's block entities start their slots with their first tick. */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type != ModBlockEntities.HULL_LINK.get() ? null : (at, pos, now, entity) -> ((HullLinkBlockEntity) entity).tick();
    }
}
