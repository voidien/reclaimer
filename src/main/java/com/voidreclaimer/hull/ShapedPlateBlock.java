package com.voidreclaimer.hull;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.BlockWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A hull plate in any of its {@link PlateShape}s: one block a grade or paint, the shape and the way it is turned in its state, so a ship's
 * physics gives each its own collision. It has no item of its own: a plate makes it and it gives a plate back ({@link PlateItem}). It
 * wears as a plate does. A wrench turns it to the next way round.
 */
public class ShapedPlateBlock extends Block implements SimpleWaterloggedBlock, IWrenchable {
    public static final EnumProperty<PlateShape> SHAPE = EnumProperty.create("shape", PlateShape.class);
    /** Where a slope's high side is, the side a panel stands against, or the way a lying pillar runs. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The shape's other half: hung upside down, or laid on its side ({@link PlateShape.Way#UPRIGHT}). */
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public ShapedPlateBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SHAPE, PlateShape.SLOPE).setValue(FACING, Direction.SOUTH).setValue(HALF, Half.BOTTOM)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SHAPE, FACING, HALF, WATERLOGGED, BlockWearStage.STAGE);
    }

    /** The shape as it goes in for a player who places it: turned by where they look and what they click ({@link PlateTurn#placed}). */
    public BlockState placed(BlockPlaceContext context, PlateShape shape) {
        BlockPos pos = context.getClickedPos();
        Vec3 hit = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        PlateTurn turn = PlateTurn.placed(shape, context.getClickedFace(), context.getHorizontalDirection(), hit);
        return defaultBlockState().setValue(SHAPE, shape).setValue(FACING, turn.facing()).setValue(HALF, turn.half())
                .setValue(WATERLOGGED, context.getLevel().getFluidState(pos).is(Fluids.WATER));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placed(context, PlateShape.SLOPE);
    }

    /** The same block turned to its next way round ({@link PlateTurn#next}). Every way it can lie comes up. */
    public static BlockState turned(BlockState state) {
        PlateTurn turn = new PlateTurn(state.getValue(FACING), state.getValue(HALF)).next(state.getValue(SHAPE));
        return state.setValue(FACING, turn.facing()).setValue(HALF, turn.half());
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (!context.getLevel().isClientSide) {
            context.getLevel().setBlock(context.getClickedPos(), turned(state), Block.UPDATE_ALL);
            IWrenchable.playRotateSound(context.getLevel(), context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SHAPE).boxes(state.getValue(FACING), state.getValue(HALF));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction facing = state.getValue(FACING);
        if (state.getValue(SHAPE).way() != PlateShape.Way.CORNER) {
            return state.setValue(FACING, mirror.mirror(facing));
        }
        // A corner lies between its facing and the side left of that: mirrored, the two change places.
        Direction a = mirror.mirror(facing);
        Direction b = mirror.mirror(facing.getCounterClockWise());
        return state.setValue(FACING, a.getCounterClockWise() == b ? a : b);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, side, beside, level, pos, besidePos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type == PathComputationType.WATER && state.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
    }

    /** Earth's weather wears it now and then ({@link BlockWeather}). */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockWeather.randomTick(state, level, pos, random);
    }
}
