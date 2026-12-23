package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pipe that carries nothing, for the look of a hull (n1222b-q-details): it bends and branches as it is laid. A new piece joins the pipe it is put
 * on and the open ends beside it, never the middle of a run that passes by; with none of those it holds to the block it is put on. A wrench opens
 * or shuts the arm it points at. Two pieces side by side always agree on whether they are joined.
 */
public class HullPipeBlock extends Block implements IWrenchable {
    public static final MapCodec<HullPipeBlock> CODEC = simpleCodec(HullPipeBlock::new);
    /** The shape for each choice of arms: bit {@code side.ordinal()} is the one toward {@code side}. */
    private static final VoxelShape[] SHAPES = new VoxelShape[64];

    static {
        for (int arms = 0; arms < SHAPES.length; arms++) {
            VoxelShape shape = Block.box(5, 5, 5, 11, 11, 11);
            for (Direction side : Direction.values()) {
                if ((arms >> side.ordinal() & 1) != 0) {
                    shape = Shapes.or(shape, Block.box(side == Direction.WEST ? 0 : side == Direction.EAST ? 11 : 5, side == Direction.DOWN ? 0 : side == Direction.UP ? 11 : 5,
                            side == Direction.NORTH ? 0 : side == Direction.SOUTH ? 11 : 5, side == Direction.WEST ? 5 : side == Direction.EAST ? 16 : 11,
                            side == Direction.DOWN ? 5 : side == Direction.UP ? 16 : 11, side == Direction.NORTH ? 5 : side == Direction.SOUTH ? 16 : 11));
                }
            }
            SHAPES[arms] = shape.optimize();
        }
    }

    public HullPipeBlock(Properties properties) {
        super(properties);
        registerDefaultState(withArms(defaultBlockState(), 0));
    }

    @Override
    protected MapCodec<? extends HullPipeBlock> codec() {
        return CODEC;
    }

    /** Whether there is an arm toward {@code side}. */
    public static BooleanProperty arm(Direction side) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(side);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction side : Direction.values()) {
            builder.add(arm(side));
        }
    }

    /** Its arms, a bit for each {@link Direction}. */
    public static int arms(BlockState state) {
        int arms = 0;
        for (Direction side : Direction.values()) {
            arms |= state.getValue(arm(side)) ? 1 << side.ordinal() : 0;
        }
        return arms;
    }

    private static BlockState withArms(BlockState state, int arms) {
        for (Direction side : Direction.values()) {
            state = state.setValue(arm(side), (arms >> side.ordinal() & 1) != 0);
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction on = context.getClickedFace().getOpposite();
        int arms = 0;
        for (Direction side : Direction.values()) {
            BlockState beside = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            if (beside.is(this) && (side == on || Integer.bitCount(arms(beside)) < 2)) {
                arms |= 1 << side.ordinal();
            }
        }
        return withArms(defaultBlockState(), arms == 0 ? 1 << on.ordinal() : arms);
    }

    /** A piece beside it says whether they are joined; anything else leaves the arm as it is. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return neighbour.is(this) ? state.setValue(arm(side), neighbour.getValue(arm(side.getOpposite()))) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[arms(state)];
    }

    /** The arm a click means: the one it is on, or on the middle the side it is on. */
    static Direction aimedAt(Vec3 on, Direction face) {
        Direction far = Direction.getNearest(on.x - 0.5, on.y - 0.5, on.z - 0.5);
        double out = Math.max(Math.abs(on.x - 0.5), Math.max(Math.abs(on.y - 0.5), Math.abs(on.z - 0.5)));
        return out > 3.01 / 16 ? far : face;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Direction side = aimedAt(context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos())), context.getClickedFace());
        if (!context.getLevel().isClientSide) {
            context.getLevel().setBlockAndUpdate(context.getClickedPos(), state.cycle(arm(side)));
            IWrenchable.playRotateSound(context.getLevel(), context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        int arms = 0;
        for (Direction side : Direction.values()) {
            arms |= state.getValue(arm(side)) ? 1 << turn.apply(side).ordinal() : 0;
        }
        return withArms(state, arms);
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
