package com.voidreclaimer.ship.identity;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Registry Plate (the owner's ship identity, 2026-12-24): a thin plate on a hull's side with its vessel's name and number in lit letters.
 * Plates side by side that face the same way are one plate, and the name grows to fill it ({@link PlateLayout}); each knows which of its four
 * neighbours it joins, so the rim runs only round the outside. A use opens the ship's log.
 */
public class RegistryPlateBlock extends BaseEntityBlock {
    public static final MapCodec<RegistryPlateBlock> CODEC = simpleCodec(RegistryPlateBlock::new);
    /** The way its letters face, away from the hull. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Whether a plate of the same facing is above, below, or to a reader's left or right. */
    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    /** How far it stands out from the hull, in blocks. */
    public static final double DEPTH = 2 / 16.0;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(0, 0, 14, 16, 16, 16), Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 2),
            Direction.WEST, Block.box(14, 0, 0, 16, 16, 16), Direction.EAST, Block.box(0, 0, 0, 2, 16, 16)));

    public RegistryPlateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(UP, false).setValue(DOWN, false).setValue(LEFT, false)
                .setValue(RIGHT, false));
    }

    @Override
    protected MapCodec<? extends RegistryPlateBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, UP, DOWN, LEFT, RIGHT);
    }

    /** The way to the right of a reader in front of a plate that faces {@code facing}. */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** Whether {@code other} is a plate that joins one that faces {@code facing}. */
    static boolean joins(Direction facing, BlockState other) {
        return other.getBlock() instanceof RegistryPlateBlock && other.getValue(FACING) == facing;
    }

    /** The property of {@code state} for its neighbour {@code side}, or null in front of it and behind it. */
    @Nullable
    private static BooleanProperty joint(BlockState state, Direction side) {
        Direction right = right(state.getValue(FACING));
        return side == Direction.UP ? UP : side == Direction.DOWN ? DOWN : side == right ? RIGHT : side == right.getOpposite() ? LEFT : null;
    }

    /** {@code state} joined to the plates now beside it. */
    static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BooleanProperty joint = joint(state, side);
            if (joint != null) {
                state = state.setValue(joint, joins(state.getValue(FACING), level.getBlockState(pos.relative(side))));
            }
        }
        return state;
    }

    /** On the side of a block it lies flat on it; put on top of one or under one, it faces who places it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        Direction facing = clicked.getAxis().isHorizontal() ? clicked : context.getHorizontalDirection().getOpposite();
        // Clicked beside a plate it goes on with that one, whose side was clicked.
        BlockState beside = context.getLevel().getBlockState(context.getClickedPos().relative(clicked.getOpposite()));
        if (beside.getBlock() instanceof RegistryPlateBlock && beside.getValue(FACING).getAxis() != clicked.getAxis()) {
            facing = beside.getValue(FACING);
        }
        return joined(defaultBlockState().setValue(FACING, facing), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BooleanProperty joint = joint(state, direction);
        return joint == null ? state : state.setValue(joint, joins(state.getValue(FACING), neighborState));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** In a mirror a reader's left and right change places. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state
                : state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** With another plate in hand a click puts that one beside it: the log is an empty hand's, or any other item's. */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        return stack.is(asItem()) ? net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer reader) {
            VesselBlock.open(reader, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RegistryPlateBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.REGISTRY_PLATE.get(), RegistryPlateBlockEntity::serverTick);
    }
}
