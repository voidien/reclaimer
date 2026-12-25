package com.voidreclaimer.hull.tube;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of a part of a station tube ({@link TubePart}): which of the part's blocks it is, and how the part lies, are its state, so Sable, the
 * light and an airlock's room all know its shape. {@link TubeItem} sets a whole part down at once; each block then stands, breaks and drops alone.
 */
public abstract class TubeBlock extends Block {
    private final IntegerProperty spot;
    private final IntegerProperty turn;
    /** By turn and spot: what a body meets, and what light does not pass. */
    private final VoxelShape[] shapes;
    private final VoxelShape[] shade;

    protected TubeBlock(Properties properties) {
        super(properties);
        this.spot = (IntegerProperty) stateDefinition.getProperty("spot");
        this.turn = (IntegerProperty) stateDefinition.getProperty("turn");
        int count = part().cells().size() * part().turns().size();
        this.shapes = new VoxelShape[count];
        this.shade = new VoxelShape[count];
        registerDefaultState(state(0, 0));
    }

    public static TubeBlock of(TubePart part, Properties properties) {
        // The states are made while Block's own constructor runs, before this class has any field: a captured part is there by then.
        return new TubeBlock(properties) {
            @Override
            public TubePart part() {
                return part;
            }
        };
    }

    public abstract TubePart part();

    @Override
    protected MapCodec<? extends TubeBlock> codec() {
        return simpleCodec(properties -> of(part(), properties));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(IntegerProperty.create("spot", 0, part().cells().size() - 1), IntegerProperty.create("turn", 0, part().turns().size() - 1));
    }

    /** The block at {@code spot} of the part lying as {@code turn} says. */
    public BlockState state(int turn, int spot) {
        return defaultBlockState().setValue(this.turn, turn).setValue(this.spot, spot);
    }

    public int spot(BlockState state) {
        return state.getValue(spot);
    }

    public int turn(BlockState state) {
        return state.getValue(turn);
    }

    public TubeTurn way(BlockState state) {
        return part().turns().get(turn(state));
    }

    /** Where the part's block 0, 0, 0 is, the first of its way through, for the block {@code state} at {@code pos}. */
    public BlockPos start(BlockPos pos, BlockState state) {
        return pos.subtract(way(state).turn(part().cells().get(spot(state))));
    }

    /** The part's ends in the level, for the block {@code state} at {@code pos}. */
    public List<TubePort> ports(BlockPos pos, BlockState state) {
        Vec3i start = start(pos, state);
        return part().ports().stream().map(port -> port.turned(way(state), start)).toList();
    }

    /** It is set down by its item alone, a whole part at a time. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return null;
    }

    private VoxelShape shape(BlockState state, boolean open) {
        VoxelShape[] made = open ? shade : shapes;
        int at = turn(state) * part().cells().size() + spot(state);
        VoxelShape shape = made[at];
        if (shape == null) {
            shape = Shapes.empty();
            for (AABB box : part().boxes(spot(state), open)) {
                Vec3 a = way(state).point(new Vec3(box.minX, box.minY, box.minZ));
                Vec3 b = way(state).point(new Vec3(box.maxX, box.maxY, box.maxZ));
                shape = Shapes.joinUnoptimized(shape, Shapes.create(new AABB(a, b)), net.minecraft.world.phys.shapes.BooleanOp.OR);
            }
            shape = shape.optimize();
            made[at] = shape;
        }
        return shape;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state, false);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return shape(state, true);
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    private BlockState turned(BlockState state, java.util.function.UnaryOperator<Direction> by) {
        int[] now = part().turned(turn(state), spot(state), new TubeTurn(by.apply(Direction.EAST), by.apply(Direction.UP), by.apply(Direction.SOUTH)));
        return state(now[0], now[1]);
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
