package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A thing that stands out of a hull, as long as the player makes it: an antenna's mast, a landing leg. Each piece grows away from the face it was
 * put on, or on along the piece it was put on; the last of them is the end (an antenna's arms, a leg's foot). A look and no more.
 */
public class ColumnPieceBlock extends Block implements IWrenchable {
    public static final MapCodec<ColumnPieceBlock> CODEC = RecordCodecBuilder.mapCodec(of -> of.group(Codec.INT.fieldOf("width").forGetter(piece -> piece.width),
            Codec.INT.fieldOf("foot").forGetter(piece -> piece.foot), propertiesCodec()).apply(of, ColumnPieceBlock::new));
    /** The way it grows. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether nothing goes on from it. */
    public static final BooleanProperty END = BooleanProperty.create("end");

    private final int width;
    private final int foot;
    private final Map<Direction, VoxelShape> lengths = new EnumMap<>(Direction.class);
    private final Map<Direction, VoxelShape> ends = new EnumMap<>(Direction.class);

    /**
     * @param width how wide it is, in sixteenths
     * @param foot  how wide the last quarter of its end is, in sixteenths
     */
    public ColumnPieceBlock(int width, int foot, Properties properties) {
        super(properties);
        this.width = width;
        this.foot = foot;
        for (Direction facing : Direction.values()) {
            lengths.put(facing, box(facing, width, 0, 16));
            ends.put(facing, Shapes.or(box(facing, width, 0, 12), box(facing, foot, 12, 16)));
        }
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(END, true));
    }

    private static VoxelShape box(Direction facing, int wide, int from, int to) {
        double edge = (16 - wide) / 32.0;
        return Shapes.create(OnFace.turned(facing, new AABB(edge, from / 16.0, edge, 1 - edge, to / 16.0, 1 - edge)));
    }

    @Override
    protected MapCodec<? extends ColumnPieceBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, END);
    }

    private boolean goesOn(BlockState next, Direction facing) {
        return next.is(this) && next.getValue(FACING) == facing;
    }

    /** Away from the face clicked, so a click on the end of a piece makes the column longer. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        return defaultBlockState().setValue(FACING, facing).setValue(END, !goesOn(context.getLevel().getBlockState(context.getClickedPos().relative(facing)), facing));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return side == state.getValue(FACING) ? state.setValue(END, !goesOn(neighbour, side)) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(END) ? ends : lengths).get(state.getValue(FACING));
    }

    /** Turned over by Create's wrench, a piece grows the other way. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return state.setValue(FACING, state.getValue(FACING).getOpposite());
    }

    /** What it is once turned: whether it is still the end depends on what it now points at. */
    @Override
    public BlockState updateAfterWrenched(BlockState turned, net.minecraft.world.item.context.UseOnContext context) {
        Direction facing = turned.getValue(FACING);
        return turned.setValue(END, !goesOn(context.getLevel().getBlockState(context.getClickedPos().relative(facing)), facing));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
