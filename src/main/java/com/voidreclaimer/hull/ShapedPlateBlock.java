package com.voidreclaimer.hull;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.BlockWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A hull plate in any of its {@link PlateShape}s: one block a grade or paint, the shape and the way it is turned in its state, so a ship's
 * physics gives each its own collision. It has no item of its own: a plate makes it and it gives a plate back ({@link PlateItem}). It
 * wears as a plate does. {@link ShapedBlock} has what it shares with the wired plates, lamps and windows that come in shapes.
 */
public class ShapedPlateBlock extends Block implements SimpleWaterloggedBlock, ShapedBlock {
    public static final EnumProperty<PlateShape> SHAPE = EnumProperty.create("shape", PlateShape.class, PlateShape.CUT);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public ShapedPlateBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SHAPE, PlateShape.SLOPE).setValue(FACING, Direction.SOUTH).setValue(HALF, Half.BOTTOM)
                .setValue(WATERLOGGED, false));
    }

    @Override
    public EnumProperty<PlateShape> shapeProperty() {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SHAPE, FACING, HALF, WATERLOGGED, BlockWearStage.STAGE);
    }

    /** Dry, or with water in it where it is placed in some; {@link #placed} lays it in its shape. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ShapedBlock.boxes(state);
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return ShapedBlock.rotated(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return ShapedBlock.mirrored(state, mirror);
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
