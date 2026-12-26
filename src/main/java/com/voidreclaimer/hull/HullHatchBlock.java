package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Hull Hatch: a steel panel that mounts on any face, floor, ceiling or wall (the owner's answer of 2026-11-04), and swings open on a
 * hinge. Closed, it lies against {@link #SIDE}; open, it stands against {@link #HINGE}, one of the four faces beside it. It opens by
 * hand and by redstone, and a script opens it through {@link HullDoors}.
 */
public class HullHatchBlock extends Block {
    public static final MapCodec<HullHatchBlock> CODEC = simpleCodec(HullHatchBlock::new);
    /** The face of its block the closed panel lies against. */
    public static final DirectionProperty SIDE = DirectionProperty.create("side");
    /** The face the panel swings to: never {@link #SIDE} or its opposite. */
    public static final DirectionProperty HINGE = DirectionProperty.create("hinge");
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final int THICKNESS = 3;
    private static final Map<Direction, VoxelShape> PANELS = panels();

    public HullHatchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIDE, Direction.DOWN).setValue(HINGE, Direction.NORTH).setValue(OPEN, false)
                .setValue(POWERED, false));
    }

    private static Map<Direction, VoxelShape> panels() {
        int t = THICKNESS;
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        shapes.put(Direction.DOWN, Block.box(0, 0, 0, 16, t, 16));
        shapes.put(Direction.UP, Block.box(0, 16 - t, 0, 16, 16, 16));
        shapes.put(Direction.NORTH, Block.box(0, 0, 0, 16, 16, t));
        shapes.put(Direction.SOUTH, Block.box(0, 0, 16 - t, 16, 16, 16));
        shapes.put(Direction.WEST, Block.box(0, 0, 0, t, 16, 16));
        shapes.put(Direction.EAST, Block.box(16 - t, 0, 0, 16, 16, 16));
        return shapes;
    }

    @Override
    protected MapCodec<HullHatchBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDE, HINGE, OPEN, POWERED);
    }

    /** The face its panel lies against now: {@link #SIDE} closed, {@link #HINGE} open. */
    public static Direction panelFace(BlockState state) {
        return state.getValue(OPEN) ? state.getValue(HINGE) : state.getValue(SIDE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return PANELS.get(panelFace(state));
    }

    /**
     * It lies across the way the player looks, on the near side, so it sits flush with the floor, wall or ceiling they place it in; it
     * hinges on the block they placed it against, or, placed on a floor or ceiling, on the far side from them.
     */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getNearestLookingDirection().getOpposite();
        Direction against = context.getClickedFace().getOpposite();
        Direction hinge = against.getAxis() != side.getAxis() ? against : hingeFacing(context, side);
        boolean powered = context.getLevel().hasNeighborSignal(context.getClickedPos());
        return defaultBlockState().setValue(SIDE, side).setValue(HINGE, hinge).setValue(OPEN, powered).setValue(POWERED, powered);
    }

    /** A hinge beside {@code side}: the first of the player's looking directions that lies beside it. */
    private static Direction hingeFacing(BlockPlaceContext context, Direction side) {
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis() != side.getAxis()) {
                return direction;
            }
        }
        return side.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            setOpen(level, pos, state, !state.getValue(OPEN), player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide()) {
            return;
        }
        boolean signal = level.hasNeighborSignal(pos);
        if (signal != state.getValue(POWERED)) {
            BlockState next = state.setValue(POWERED, signal);
            boolean moves = state.getValue(OPEN) != signal;
            if (moves) {
                next = next.setValue(OPEN, signal);
                playSound(null, level, pos, signal);
            }
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
            if (moves) {
                tellMoved(level, pos, signal);
            }
        }
    }

    /** Opens or closes it with its sound, as a hand would. */
    public void setOpen(Level level, BlockPos pos, BlockState state, boolean open) {
        setOpen(level, pos, state, open, null);
    }

    private void setOpen(Level level, BlockPos pos, BlockState state, boolean open, @Nullable Player player) {
        if (state.getValue(OPEN) == open) {
            return;
        }
        level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS);
        playSound(player, level, pos, open);
        tellMoved(level, pos, open);
    }

    private static void tellMoved(Level level, BlockPos pos, boolean open) {
        HullDoors.tellMoved(level, List.of(pos.immutable()), open ? 0f : 1f, open ? 1f : 0f);
    }

    private static void playSound(@Nullable Player player, Level level, BlockPos pos, boolean open) {
        level.playSound(player, pos, open ? HullDoors.HULL.trapdoorOpen() : HullDoors.HULL.trapdoorClose(), SoundSource.BLOCKS, 1.0f,
                level.getRandom().nextFloat() * 0.1f + 0.9f);
        level.gameEvent(player, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return state.getValue(OPEN);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(SIDE, rotation.rotate(state.getValue(SIDE))).setValue(HINGE, rotation.rotate(state.getValue(HINGE)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(SIDE, mirror.mirror(state.getValue(SIDE))).setValue(HINGE, mirror.mirror(state.getValue(HINGE)));
    }
}
