package com.voidreclaimer.fabricator;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModTags;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A cable that carries a Fabricator's storage link along (the owner's idea of 2026-11-16, {@code b1116-storage-cable}): the containers
 * touching any cable of a run that touches the Fabricator count as touching it ({@link StorageLinks#around}, {@link CableNetwork}), so a
 * chest can stand where the Fabricator cannot reach. It holds no items and no power and has no block entity; what it does is the rule in
 * {@code StorageLinks}. It gets an arm toward each neighbour it can link, drawn and hit: another cable, a Fabricator or Blueprint Printer
 * that reads the link, and a container that counts as storage. A computer reads it through {@code compat/cc/StorageLinkCablePeripheral}.
 * It can be waterlogged, as the wired plate and conduit can (cable-waterlogged, 2026-12-01): one placed in water keeps the water, and
 * water flows on round it.
 */
public class StorageLinkCableBlock extends Block implements SimpleWaterloggedBlock {
    public static final MapCodec<StorageLinkCableBlock> CODEC = simpleCodec(StorageLinkCableBlock::new);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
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

    public StorageLinkCableBlock(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState();
        for (BooleanProperty side : SIDES.values()) {
            state = state.setValue(side, false);
        }
        registerDefaultState(state.setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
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
        SIDES.values().forEach(builder::add);
        builder.add(WATERLOGGED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(WATERLOGGED,
                context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
        for (Direction direction : Direction.values()) {
            BlockPos next = context.getClickedPos().relative(direction);
            state = state.setValue(SIDES.get(direction), joins(context.getLevel().getBlockState(next)));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            // The water in it goes on flowing: it asks for its tick, as a waterlogged slab does.
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return state.setValue(SIDES.get(direction), joins(neighborState));
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /**
     * Whether a block is one the cable links to, so it has an arm toward it: another cable, a block that reads the storage link (the
     * Fabricator, the Blueprint Printer), or storage that counts ({@link StorageLinks#counts}).
     */
    public static boolean joins(BlockState state) {
        return state.is(ModTags.STORAGE_LINK_CABLES) || state.getBlock() instanceof FabricatorBlock
                || state.getBlock() instanceof com.voidreclaimer.blueprint.BlueprintPrinterBlock || StorageLinks.counts(state);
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
