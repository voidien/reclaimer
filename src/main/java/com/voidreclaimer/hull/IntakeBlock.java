package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An Intake (engine-pieces, the owner's answers of 2026-12-25): an air scoop on any face of a hull, its mouth to any of the four sides. Flown mouth first through a cloud or a comet's tail it scoops dust into a tank beside it ({@link IntakeBlockEntity}). */
public class IntakeBlock extends Block implements IWrenchable, EntityBlock {
    public static final MapCodec<IntakeBlock> CODEC = simpleCodec(IntakeBlock::new);
    /** Away from what it lies on. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Quarter turns of its mouth from the north of a scoop on a floor, with the clock ({@link OnFace}). */
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 3);
    private static final Map<Direction, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            Map<Direction, VoxelShape> by = new EnumMap<>(Direction.class);
            for (int turn = 0; turn < 4; turn++) {
                Direction mouth = mouth(facing, turn);
                VoxelShape shape = Shapes.empty();
                // The slant of the hood in four steps, each as high as the hood in its middle, the highest at the mouth.
                for (int step = 0; step < 4; step++) {
                    shape = Shapes.or(shape, Shapes.create(step(facing, mouth, step / 4.0, (11 - 1.7 * step) / 16)));
                }
                by.put(mouth, shape.optimize());
            }
            SHAPES.put(facing, by);
        }
    }

    public IntakeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(TURN, 0));
    }

    /** What of the block is under {@code high} from the face and no nearer the mouth's side than {@code behind}. */
    private static AABB step(Direction facing, Direction mouth, double behind, double high) {
        return new AABB(0, 0, 0, 1, 1, 1).contract(facing.getStepX() * (1 - high), facing.getStepY() * (1 - high), facing.getStepZ() * (1 - high))
                .contract(mouth.getStepX() * behind, mouth.getStepY() * behind, mouth.getStepZ() * behind);
    }

    /** Where its mouth looks. */
    public static Direction mouth(BlockState state) {
        return mouth(state.getValue(FACING), state.getValue(TURN));
    }

    private static Direction mouth(Direction facing, int turn) {
        return OnFace.world(facing, Direction.from2DDataValue(turn + 2));
    }

    /** {@code state} on the face {@code facing} with its mouth to {@code mouth}, which lies along that face. */
    public static BlockState looking(BlockState state, Direction facing, Direction mouth) {
        return state.setValue(FACING, facing).setValue(TURN, (OnFace.local(facing, mouth).get2DDataValue() + 2) % 4);
    }

    /** On the face clicked, its mouth to the one who puts it there: of the four sides, the one they look from. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        for (Direction look : context.getNearestLookingDirections()) {
            if (look.getAxis() != facing.getAxis()) {
                return looking(defaultBlockState(), facing, look.getOpposite());
            }
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    /** A wrench turns its mouth a quarter, whichever side it is held to: the scoop stays on its face. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return state.cycle(TURN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING)).get(mouth(state));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        return looking(state, turn.apply(state.getValue(FACING)), turn.apply(mouth(state)));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror::mirror);
    }

    /** How a block state file draws one: the model whose mouth looks north, or the one whose mouth looks west ({@code across}), turned by x and then y. */
    public record Laid(boolean across, int x, int y) {
        public static Laid of(BlockState state) {
            return of(state.getValue(FACING), mouth(state));
        }

        static Laid of(Direction facing, Direction mouth) {
            for (boolean across : new boolean[] {false, true}) {
                for (int x = 0; x < 360; x += 90) {
                    for (int y = 0; y < 360; y += 90) {
                        if (turn(Direction.UP, x, y) == facing && turn(across ? Direction.WEST : Direction.NORTH, x, y) == mouth) {
                            return new Laid(across, x, y);
                        }
                    }
                }
            }
            throw new IllegalStateException("no turn of either model lies on " + facing + " and looks " + mouth);
        }

        static Direction turn(Direction way, int x, int y) {
            for (int i = 0; i < x; i += 90) {
                way = way.getAxis() == Direction.Axis.X ? way : way.getClockWise(Direction.Axis.X);
            }
            for (int i = 0; i < y; i += 90) {
                way = way.getAxis() == Direction.Axis.Y ? way : way.getClockWise();
            }
            return way;
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IntakeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel server ? (at, pos, now, entity) -> {
            if (entity instanceof IntakeBlockEntity intake) {
                intake.serverTick(server);
            }
        } : null;
    }

    @Override
    protected MapCodec<IntakeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TURN);
    }
}
