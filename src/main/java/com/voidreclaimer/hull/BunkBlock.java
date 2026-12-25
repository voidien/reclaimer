package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Half a bunk, its long side to whoever set it down. The first is a head, with a pillow; one set down to the right of a head is its foot, and one to the
 * right of a foot is the head of the next, so a row of them is a row of beds. Nobody sleeps in one: a look and no more.
 */
public class BunkBlock extends FloorPieceBlock {
    public static final MapCodec<BunkBlock> CODEC = simpleCodec(BunkBlock::new);
    /** Whether it is the half with the pillow. */
    public static final BooleanProperty HEAD = BooleanProperty.create("head");
    private static final VoxelShape BASE = Block.box(0, 0, 0, 16, 9, 16);
    private static final Map<Direction, VoxelShape> HEADS = eachWay(Shapes.or(BASE, Block.box(13, 9, 0, 16, 16, 16)));
    private static final Map<Direction, VoxelShape> FEET = eachWay(Shapes.or(BASE, Block.box(0, 9, 0, 1.75, 10.75, 16)));

    public BunkBlock(Properties properties) {
        super(16, 9, properties);
        registerDefaultState(defaultBlockState().setValue(HEAD, true));
    }

    @Override
    protected MapCodec<? extends BunkBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEAD);
    }

    /** The side its pillow is on, or would be: the left of whoever looks at its front. */
    public static Direction headSide(BlockState state) {
        return state.getValue(FACING).getClockWise();
    }

    private BlockState beside(BlockState state, BlockState toTheHead) {
        return state.setValue(HEAD, !(toTheHead.is(this) && toTheHead.getValue(FACING) == state.getValue(FACING) && toTheHead.getValue(HEAD)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return beside(state, context.getLevel().getBlockState(context.getClickedPos().relative(headSide(state))));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return side == headSide(state) ? beside(state, neighbour) : state;
    }

    /** What it is once Create's wrench has turned it: whose foot it is depends on what is beside it now. */
    @Override
    public BlockState updateAfterWrenched(BlockState turned, UseOnContext context) {
        return beside(turned, context.getLevel().getBlockState(context.getClickedPos().relative(headSide(turned))));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(HEAD) ? HEADS : FEET).get(state.getValue(FACING));
    }

    /** In a mirror the left is the right, so the two halves of a bed change places. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : super.mirror(state, mirror).cycle(HEAD);
    }
}
