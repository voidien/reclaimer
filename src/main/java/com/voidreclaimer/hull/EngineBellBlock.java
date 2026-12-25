package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An Engine Bell (engine-pieces, the owner's answers of 2026-12-25): blocks side by side whose mouths look the same way are one bell of their
 * square, 1 x 1 to 6 x 6 ({@link BellSquares}). It pushes nothing; it glows while the vessel it is on is pushed the way it would push
 * ({@link BellThrust}). A block's place in its bell is state, so a vessel, a print and the client all have it without asking. The mount is
 * the block's model; the bell itself is drawn by its first block ({@code client/render/EngineBellRenderer}).
 */
public class EngineBellBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<EngineBellBlock> CODEC = simpleCodec(EngineBellBlock::new);
    /** The way its mouth looks, where the exhaust of an engine would go. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 1, BellSquares.MOST);
    public static final IntegerProperty ACROSS = IntegerProperty.create("across", 0, BellSquares.MOST - 1);
    public static final IntegerProperty UP = IntegerProperty.create("up", 0, BellSquares.MOST - 1);
    /** The most blocks of one patch that are looked at: a wall of 64 by 64. */
    private static final int PATCH = 4096;
    /** The blocks whose patch was cut this tick: a patch set at once has a tick for each of its blocks, and one cut does for all. */
    private static final TickMarks SETTLED = new TickMarks();

    public EngineBellBlock(Properties properties) {
        super(properties);
        registerDefaultState(at(defaultBlockState().setValue(FACING, Direction.UP), BellSquares.Place.ALONE));
    }

    @Override
    protected MapCodec<EngineBellBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SIZE, ACROSS, UP);
    }

    /** Its place in its bell. */
    public static BellSquares.Place place(BlockState state) {
        int size = state.getValue(SIZE);
        // A state set by command can say a place outside its square.
        return new BellSquares.Place(size, Math.min(size - 1, state.getValue(ACROSS)), Math.min(size - 1, state.getValue(UP)));
    }

    private static BlockState at(BlockState state, BellSquares.Place place) {
        return state.setValue(SIZE, place.size()).setValue(ACROSS, place.across()).setValue(UP, place.up());
    }

    /** Away from the face it is put on; beside another bell, the same way as that one. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockState on = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        boolean beside = on.is(this) && on.getValue(FACING).getAxis() != face.getAxis();
        return defaultBlockState().setValue(FACING, beside ? on.getValue(FACING) : face);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server) {
            settle(server, pos);
        }
    }

    /** Set by anything but a hand, or turned: its patch is cut again next tick, once whatever else is being set is there. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide() && (!old.is(this) || old.getValue(FACING) != state.getValue(FACING))) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (side.getAxis() != state.getValue(FACING).getAxis()) {
            level.scheduleTick(pos, this, 1);
        }
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!SETTLED.has(level, level.getGameTime(), pos)) {
            settle(level, pos).forEach(at -> SETTLED.add(level, level.getGameTime(), at));
        }
    }

    /** Cuts the patch {@code pos} is in into bells, and tells each block its place; the patch. One that is right already is left alone. */
    static List<BlockPos> settle(ServerLevel level, BlockPos pos) {
        BlockState start = level.getBlockState(pos);
        if (!(start.getBlock() instanceof EngineBellBlock)) {
            return List.of();
        }
        Direction facing = start.getValue(FACING);
        Direction.Axis axis = facing.getAxis();
        List<BlockPos> patch = DoorGroups.flood(pos.immutable(), at -> java.util.Arrays.stream(Direction.values()).filter(way -> way.getAxis() != axis).map(at::relative)
                .filter(next -> level.isLoaded(next) && joins(level.getBlockState(next), facing)).toList(), PATCH);
        Map<BellSquares.Cell, BlockPos> cells = new HashMap<>();
        patch.forEach(at -> cells.put(new BellSquares.Cell(IrisHatches.across(at, axis), IrisHatches.up(at, axis)), at));
        BellSquares.of(cells.keySet()).forEach((cell, place) -> {
            BlockPos at = cells.get(cell);
            BlockState state = level.getBlockState(at);
            if (!place(state).equals(place)) {
                level.setBlock(at, at(state, place), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        });
        return patch;
    }

    private static boolean joins(BlockState state, Direction facing) {
        return state.getBlock() instanceof EngineBellBlock && state.getValue(FACING) == facing;
    }

    /** The rows a bell whose first block is at {@code first} has to stand in, its own included: up to the first row with anything in it. */
    public static int rows(BlockGetter level, BlockPos first, BlockState state) {
        Direction facing = state.getValue(FACING);
        int size = state.getValue(SIZE);
        int most = BellShape.rows(size);
        for (int row = 1; row < most; row++) {
            for (int across = 0; across < size; across++) {
                for (int up = 0; up < size; up++) {
                    if (!level.getBlockState(IrisHatches.offset(first, facing.getAxis(), across, up).relative(facing, row)).isAir()) {
                        return row;
                    }
                }
            }
        }
        return most;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BellShape.boxes(state.getValue(FACING), place(state));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** A wrench turns this one block, which leaves its bell. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return at(IWrenchable.super.getRotatedBlockState(state, side), BellSquares.Place.ALONE);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EngineBellBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || !place(state).first() ? null : createTickerHelper(type, ModBlockEntities.ENGINE_BELL.get(), EngineBellBlockEntity::serverTick);
    }

    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        Direction facing = state.getValue(FACING);
        return at(state.setValue(FACING, turn.apply(facing)), BellSquares.turned(place(state), facing.getAxis(), turn));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror::mirror);
    }
}
