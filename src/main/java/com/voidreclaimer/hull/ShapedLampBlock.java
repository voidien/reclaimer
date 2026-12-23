package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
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

/** A hull lamp in one of the hull's sloping shapes ({@link PlateShape#SLOPING}): it shines, takes dye and passes power on as a whole one does. */
public class ShapedLampBlock extends ShipLightBlock implements ShapedBlock {
    public static final MapCodec<ShapedLampBlock> CODEC = simpleCodec(ShapedLampBlock::new);
    public static final EnumProperty<PlateShape> SHAPE = EnumProperty.create("shape", PlateShape.class, PlateShape.SLOPING);

    public ShapedLampBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SHAPE, PlateShape.SLOPE).setValue(FACING, Direction.SOUTH).setValue(HALF, Half.BOTTOM));
    }

    @Override
    protected MapCodec<ShapedLampBlock> codec() {
        return CODEC;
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

    /** A wrench turns it; any other click reads it out, as a whole one. */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        return ShapedBlock.wrench(stack) ? net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }
}
