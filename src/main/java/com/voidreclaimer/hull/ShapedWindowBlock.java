package com.voidreclaimer.hull;

import com.voidreclaimer.blockwear.WearingTransparent;
import com.voidreclaimer.registry.ModBlocks;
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
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A viewport in one of the hull's sloping shapes ({@link PlateShape#GLAZED}), for a canopy or a raked window. It wears as a whole one does. */
public class ShapedWindowBlock extends WearingTransparent implements ShapedBlock {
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

    /** A pane that lies flat against another window is not drawn: beside a whole viewport, or where the window beside it covers all of this one's side. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState beside, Direction side) {
        return beside.is(ModBlocks.VIEWPORT.get())
                || beside.is(this) && !Shapes.joinIsNotEmpty(ShapedBlock.boxes(state).getFaceShape(side), ShapedBlock.boxes(beside).getFaceShape(side.getOpposite()), BooleanOp.ONLY_FIRST);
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
