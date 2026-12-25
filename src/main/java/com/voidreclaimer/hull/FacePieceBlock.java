package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A flat piece with an up and a down, on any face of a hull. On a wall it stands upright; on a floor or a ceiling its foot is toward the player.
 * Create's wrench turns it a quarter on its face. A look and no more, but for the ones that are climbed ({@link ClimbPieceBlock}) and those that store ({@link Stowage}).
 */
public class FacePieceBlock extends Block implements IWrenchable {
    public static final MapCodec<FacePieceBlock> CODEC = RecordCodecBuilder.mapCodec(of -> of.group(ExtraCodecs.intRange(1, 16).fieldOf("height").forGetter(piece -> piece.height),
            propertiesCodec()).apply(of, FacePieceBlock::new));
    /** Away from the face it is on. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether it lies across its face: a quarter turn from upright. */
    public static final BooleanProperty ACROSS = BooleanProperty.create("across");

    private final int height;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    /** @param height how far it stands off its face, in sixteenths */
    public FacePieceBlock(int height, Properties properties) {
        super(properties);
        this.height = height;
        for (Direction facing : Direction.values()) {
            shapes.put(facing, Shapes.create(OnFace.turned(facing, new AABB(0, 0, 0, 1, height / 16.0, 1))));
        }
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(ACROSS, false));
    }

    /** How far it stands off its face, in sixteenths. */
    protected int height() {
        return height;
    }

    @Override
    protected MapCodec<? extends FacePieceBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACROSS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        return defaultBlockState().setValue(FACING, facing).setValue(ACROSS, facing.getAxis().isVertical() && context.getHorizontalDirection().getAxis() == Direction.Axis.X);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    /** Create's wrench turns it, also a piece that opens or answers a click: without this the click would be the block's own and never reach the wrench. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return ShapedBlock.wrench(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** A quarter turn on the face it is on, whichever side the wrench is on. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return state.cycle(ACROSS);
    }

    /** The way its upright lines run. */
    public static Direction.Axis runs(BlockState state) {
        return OnFace.world(state.getValue(FACING), state.getValue(ACROSS) ? Direction.EAST : Direction.SOUTH).getAxis();
    }

    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        Direction facing = turn.apply(state.getValue(FACING));
        Direction.Axis runs = turn.apply(Direction.fromAxisAndDirection(runs(state), Direction.AxisDirection.POSITIVE)).getAxis();
        return state.setValue(FACING, facing).setValue(ACROSS, OnFace.world(facing, Direction.SOUTH).getAxis() != runs);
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
