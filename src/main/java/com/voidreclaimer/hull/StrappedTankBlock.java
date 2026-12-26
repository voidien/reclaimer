package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.control.ReadoutClick;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Strapped Fuel Tank (engine-pieces, the owner's answers of 2026-12-25): a round tank a block thick, lying or standing. Pieces one after another
 * along it are one long tank with a dome at each end, and hold a fluid together ({@link StrappedTankBlockEntity}). Two pieces with different
 * fluids are two tanks, and each has its dome there. Which ends are joined is state, so a vessel, a print and the client all have it without asking.
 */
public class StrappedTankBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<StrappedTankBlock> CODEC = simpleCodec(StrappedTankBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    /** Whether the tank goes on below, or to the west or north. */
    public static final BooleanProperty LOW = BooleanProperty.create("low");
    /** Whether the tank goes on above, or to the east or south. */
    public static final BooleanProperty HIGH = BooleanProperty.create("high");
    /** Half the tank's thickness, in sixteenths. */
    public static final int RADIUS = 7;
    /** The flat of a side of the eight-sided tank, either way from its middle. */
    public static final float FLAT = 2.9f;
    /** How far a dome stands in from the end of its block. */
    public static final int END = 1;
    private static final VoxelShape[] SHAPES = new VoxelShape[12];

    public StrappedTankBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.Y).setValue(LOW, false).setValue(HIGH, false));
    }

    @Override
    protected MapCodec<StrappedTankBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, LOW, HIGH);
    }

    /** Out from the face it is put on, as a log goes: on a tank's end it makes that tank longer. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis()), context.getLevel(), context.getClickedPos());
    }

    /** {@code state} at {@code pos}, its ends open to the pieces that stand there and hold no other fluid. */
    public static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        BlockPos low = pos.relative(state.getValue(AXIS), -1), high = pos.relative(state.getValue(AXIS), 1);
        return state.setValue(LOW, joins(state, level, pos, level.getBlockState(low), low)).setValue(HIGH, joins(state, level, pos, level.getBlockState(high), high));
    }

    private static boolean joins(BlockState state, BlockGetter level, BlockPos pos, BlockState other, BlockPos at) {
        return goesOn(other, state.getValue(AXIS))
                && !(level.getBlockEntity(pos) instanceof StrappedTankBlockEntity here && level.getBlockEntity(at) instanceof StrappedTankBlockEntity there && here.apartFrom(there));
    }

    static boolean goesOn(BlockState state, Direction.Axis axis) {
        return state.getBlock() instanceof StrappedTankBlock && state.getValue(AXIS) == axis;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        Direction.Axis axis = state.getValue(AXIS);
        return side.getAxis() != axis ? state : state.setValue(side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? HIGH : LOW, joins(state, level, pos, neighbour, neighbourPos));
    }

    /** A print sets the pieces before what they hold, so the ends are looked at again a little later. A vessel's move skips this: {@link StrappedTankBlockEntity#onLoad}. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide() && !state.is(old.getBlock())) {
            level.scheduleTick(pos, this, StrappedTankBlockEntity.TELL);
        }
    }

    /** Broken, it hands what it held to the pieces it was one tank with. A vessel that lifts it has emptied it first, and copied what it held. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!state.is(now.getBlock()) && !moving && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof StrappedTankBlockEntity tank) {
            tank.handOver(server, state.getValue(AXIS));
        }
        super.onRemove(state, level, pos, now, moving);
    }

    /** What changed since the last one goes out to clients and comparators ({@link StrappedTankBlockEntity#TELL}); a neighbour with another fluid gets a dome. */
    @Override
    protected void tick(BlockState was, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState state = joined(was, level, pos);
        if (state != was) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
        }
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        level.updateNeighbourForOutputSignal(pos, this);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** 0 empty, 15 full, the same on every piece of a tank. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof StrappedTankBlockEntity tank)) {
            return 0;
        }
        StrappedTankBlockEntity.Row row = tank.row();
        return row.total() == 0 ? 0 : 1 + (int) (14L * row.total() / row.capacity());
    }

    /** Create's wrench turns it, where any other click reads out what it holds. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return ShapedBlock.wrench(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StrappedTankBlockEntity tank) {
            List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
            tank.addMachineLines(lines);
            player.displayClientMessage(lines.getFirst(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int at = state.getValue(AXIS).ordinal() * 4 + (state.getValue(LOW) ? 1 : 0) + (state.getValue(HIGH) ? 2 : 0);
        if (SHAPES[at] == null) {
            double from = state.getValue(LOW) ? 0 : END / 16.0, to = state.getValue(HIGH) ? 1 : 1 - END / 16.0;
            double out = RADIUS / 16.0, in = (RADIUS + FLAT) / 32.0, flat = FLAT / 16.0;
            SHAPES[at] = Shapes.or(box(state.getValue(AXIS), from, to, out, flat), box(state.getValue(AXIS), from, to, flat, out), box(state.getValue(AXIS), from, to, in, in));
        }
        return SHAPES[at];
    }

    private static VoxelShape box(Direction.Axis axis, double from, double to, double a, double b) {
        return Shapes.create(switch (axis) {
            case X -> new AABB(from, 0.5 - a, 0.5 - b, to, 0.5 + a, 0.5 + b);
            case Y -> new AABB(0.5 - a, from, 0.5 - b, 0.5 + a, to, 0.5 + b);
            case Z -> new AABB(0.5 - a, 0.5 - b, from, 0.5 + a, 0.5 + b, to);
        });
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StrappedTankBlockEntity(pos, state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation.rotate(Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror.mirror(Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE)));
    }

    /** With its high end where {@code high} points. */
    private static BlockState turned(BlockState state, Direction high) {
        boolean over = high.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        return state.setValue(AXIS, high.getAxis()).setValue(LOW, state.getValue(over ? HIGH : LOW)).setValue(HIGH, state.getValue(over ? LOW : HIGH));
    }
}
