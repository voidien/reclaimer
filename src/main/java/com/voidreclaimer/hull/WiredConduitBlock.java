package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * A thin conduit that carries Forge Energy through a hull (i007, the second half after the {@link WiredPlateBlock}): the same power
 * rules as the plate (it is the same block entity, so the buffer, the capability, the goggles and the CC peripheral are the plate's),
 * in a pipe the width of a post. It gets an arm toward each neighbour that is a wired block or takes power, so it bends and branches
 * wherever it is run; the arms are only what is drawn and what can be hit. Power moves the same way with or without an arm.
 */
public class WiredConduitBlock extends WiredPlateBlock {
    public static final MapCodec<WiredConduitBlock> CODEC = simpleCodec(WiredConduitBlock::new);
    private static final Map<Direction, BooleanProperty> SIDES = new EnumMap<>(Map.of(
            Direction.NORTH, BlockStateProperties.NORTH,
            Direction.EAST, BlockStateProperties.EAST,
            Direction.SOUTH, BlockStateProperties.SOUTH,
            Direction.WEST, BlockStateProperties.WEST,
            Direction.UP, BlockStateProperties.UP,
            Direction.DOWN, BlockStateProperties.DOWN));
    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5),
            Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 5, 11, 11),
            Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
            Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11),
            Direction.UP, Block.box(5, 11, 5, 11, 16, 11)));
    /** The shape for each combination of arms: bit {@code d.ordinal()} is set when the arm toward {@code d} is. */
    private static final VoxelShape[] SHAPES = shapes();

    public WiredConduitBlock(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState();
        for (BooleanProperty side : SIDES.values()) {
            state = state.setValue(side, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends WiredPlateBlock> codec() {
        return CODEC;
    }

    /** The property that says whether there is an arm toward {@code side}. */
    public static BooleanProperty side(Direction side) {
        return SIDES.get(side);
    }

    private static VoxelShape[] shapes() {
        VoxelShape[] all = new VoxelShape[64];
        for (int mask = 0; mask < all.length; mask++) {
            VoxelShape shape = CORE;
            for (Direction direction : Direction.values()) {
                if ((mask & (1 << direction.ordinal())) != 0) {
                    shape = Shapes.or(shape, ARMS.get(direction));
                }
            }
            all[mask] = shape.optimize();
        }
        return all;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        SIDES.values().forEach(builder::add);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return armsAt(waterloggedIn(defaultBlockState(), context), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        keepWaterFlowing(state, level, pos);
        return state.setValue(SIDES.get(direction), joins(level, neighborPos, neighborState, direction));
    }

    private static BlockState armsAt(BlockState state, LevelAccessor level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos next = pos.relative(direction);
            state = state.setValue(SIDES.get(direction), joins(level, next, level.getBlockState(next), direction));
        }
        return state;
    }

    /** Whether the block at {@code next}, which {@code side} of the conduit touches, is wired or takes power: the conduit then has an arm to it. */
    private static boolean joins(LevelAccessor level, BlockPos next, BlockState nextState, Direction side) {
        if (nextState.getBlock() instanceof WiredPlateBlock) {
            return true;
        }
        return level instanceof Level real && real.isLoaded(next)
                && real.getCapability(Capabilities.EnergyStorage.BLOCK, next, side.getOpposite()) != null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction direction : Direction.values()) {
            if (state.getValue(SIDES.get(direction))) {
                mask |= 1 << direction.ordinal();
            }
        }
        return SHAPES[mask];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(SIDES.get(rotation.rotate(direction)), state.getValue(SIDES.get(direction)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case LEFT_RIGHT -> swap(state, Direction.NORTH, Direction.SOUTH);
            case FRONT_BACK -> swap(state, Direction.EAST, Direction.WEST);
            default -> state;
        };
    }

    private static BlockState swap(BlockState state, Direction one, Direction other) {
        return state.setValue(SIDES.get(one), state.getValue(SIDES.get(other))).setValue(SIDES.get(other), state.getValue(SIDES.get(one)));
    }
}
