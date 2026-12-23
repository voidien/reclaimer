package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A cowling for engines (n1222b-q-details): put round a thruster, eight of them make one eight-sided housing with a copper lip at the exhaust, and
 * rows behind each other make it longer. It has a front ({@link #FACING}, where the exhaust goes) and is cut to what it touches ({@link
 * HousingShape}). A look only: a thruster works the same with or without it.
 */
public class EngineHousingBlock extends Block implements IWrenchable {
    public static final MapCodec<EngineHousingBlock> CODEC = simpleCodec(EngineHousingBlock::new);
    /** The way the exhaust goes. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether something touches each of {@link HousingShape#SIDES}, as if the exhaust went up. */
    private static final List<BooleanProperty> JOINED = List.of(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST);

    public EngineHousingBlock(Properties properties) {
        super(properties);
        registerDefaultState(joined(defaultBlockState().setValue(FACING, Direction.UP), 0));
    }

    @Override
    protected MapCodec<? extends EngineHousingBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        JOINED.forEach(builder::add);
    }

    /** Which sides something touches, as {@link HousingShape} counts them. */
    public static int sides(BlockState state) {
        int sides = 0;
        for (int i = 0; i < JOINED.size(); i++) {
            sides |= state.getValue(JOINED.get(i)) ? 1 << i : 0;
        }
        return sides;
    }

    private static BlockState joined(BlockState state, int sides) {
        for (int i = 0; i < JOINED.size(); i++) {
            state = state.setValue(JOINED.get(i), (sides >> i & 1) != 0);
        }
        return state;
    }

    /** Whether a housing with its exhaust along {@code facing} has something at its {@code side}: another along the same line, or any block with a middle to lean on. */
    private static boolean touches(BlockGetter level, BlockPos pos, Direction facing, Direction side) {
        BlockPos beside = pos.relative(side);
        BlockState there = level.getBlockState(beside);
        return there.getBlock() instanceof EngineHousingBlock ? there.getValue(FACING).getAxis() == facing.getAxis()
                : there.isFaceSturdy(level, beside, side.getOpposite(), SupportType.CENTER);
    }

    /**
     * Beside a thruster, a housing or anything else with a front, its front goes the same way; elsewhere away from the face it is put on, as a
     * thruster's does.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockState on = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        Direction facing = on.getOptionalValue(FACING).filter(front -> front.getAxis() != face.getAxis()).orElse(face);
        BlockState state = defaultBlockState().setValue(FACING, facing);
        for (int i = 0; i < JOINED.size(); i++) {
            state = state.setValue(JOINED.get(i), touches(context.getLevel(), context.getClickedPos(), facing, OnFace.world(facing, HousingShape.SIDES.get(i))));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        Direction facing = state.getValue(FACING);
        if (side.getAxis() == facing.getAxis()) {
            return state;
        }
        return state.setValue(JOINED.get(HousingShape.SIDES.indexOf(OnFace.local(facing, side))), touches(level, pos, facing, side));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HousingShape.boxes(state.getValue(FACING), sides(state));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        Direction from = state.getValue(FACING);
        Direction to = turn.apply(from);
        int sides = 0;
        for (int i = 0; i < JOINED.size(); i++) {
            if (state.getValue(JOINED.get(i))) {
                sides |= 1 << HousingShape.SIDES.indexOf(OnFace.local(to, turn.apply(OnFace.world(from, HousingShape.SIDES.get(i)))));
            }
        }
        return joined(state.setValue(FACING, to), sides);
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
