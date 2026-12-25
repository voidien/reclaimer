package com.voidreclaimer.hull;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A viewport in any of the hull's shapes ({@link PlateShape#GLAZED}), for a canopy or a raked window. Slopes beside and above each other are one slanted
 * pane. It wears and takes dye as a whole one does.
 */
public class ShapedWindowBlock extends WindowBlock implements ShapedBlock {
    public static final EnumProperty<PlateShape> SHAPE = EnumProperty.create("shape", PlateShape.class, PlateShape.GLAZED);

    public ShapedWindowBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SHAPE, PlateShape.SLOPE).setValue(FACING, Direction.SOUTH).setValue(HALF, Half.BOTTOM));
    }

    @Override
    public EnumProperty<PlateShape> shapeProperty() {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SHAPE, FACING, HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ShapedBlock.boxes(state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return ShapedBlock.rotated(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return ShapedBlock.mirrored(state, mirror);
    }
}
