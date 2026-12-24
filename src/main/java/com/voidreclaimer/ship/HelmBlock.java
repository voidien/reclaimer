package com.voidreclaimer.ship;

import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Helm: the pilot's chair. Right-click to sit; the ship's nose is the way the chair faces. Drawn by GeckoLib from
 * {@code geo/block/helm.geo.json}. The model is nearly two blocks tall: what stops a body is only the base, and what a look finds is the whole
 * chair, with {@link HelmTopBlock} in the block above.
 */
public class HelmBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final com.mojang.serialization.MapCodec<HelmBlock> CODEC = simpleCodec(HelmBlock::new);
    /** What stops a body. */
    private static final VoxelShape BASE = Block.box(2, 0, 2, 14, 20, 14);
    /** How high the base's top is over the Helm's bottom, in blocks (1.25): where a pilot getting up stands ({@link HelmSeat#dismountSpot}). */
    public static final double BASE_TOP = BASE.max(Direction.Axis.Y);
    /** What a look finds. */
    private static final VoxelShape CHAIR = Block.box(0, 0, 0, 16, 30.5, 16);

    public HelmBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return forLook(CHAIR, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BASE;
    }

    /** {@code shape}, or nothing for someone sitting in a chair: a pilot sits inside it, and looks out through it at the ship. */
    static VoxelShape forLook(VoxelShape shape, CollisionContext context) {
        return context instanceof EntityCollisionContext looking && looking.getEntity() != null && looking.getEntity().getVehicle() instanceof HelmSeat
                ? Shapes.empty() : shape;
    }

    /**
     * The top comes with the chair however it is placed (a player, a command, the showcase), so the chair is whole at once. The Helm's own
     * tick grows one now and then too, for a chair from an old save or one whose roof was taken away. Growing it only there made a freshly
     * built chair's top a matter of timing: the showcase saw it on one build and not the next.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(state.getBlock())) {
            growTop(level, pos);
        }
    }

    /** Puts the top of the chair in the block above, if nothing else is there. */
    static void growTop(Level level, BlockPos pos) {
        if (level.getBlockState(pos.above()).isAir()) {
            level.setBlock(pos.above(), ModBlocks.HELM_TOP.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HelmBlockEntity helm) {
            if (player.isSecondaryUseActive() && player instanceof net.minecraft.server.level.ServerPlayer reader) {
                com.voidreclaimer.ship.identity.VesselBlock.open(reader, pos);
            } else {
                helm.seat(player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** A Helm that goes gives back the Create Propulsion thrusters it took: none is left firing at its last order (i100). */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server
                && level.getBlockEntity(pos) instanceof HelmBlockEntity helm) {
            helm.givePropulsionBack(server);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HelmBlockEntity(pos, state);
    }

    @SuppressWarnings("unchecked")
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.HELM.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<HelmBlockEntity>) HelmBlockEntity::serverTick;
    }
}
