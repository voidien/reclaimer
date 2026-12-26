package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.EnumMap;
import java.util.Map;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A piece of a room that stands on the floor with its back to a wall and its front to whoever set it down. A look and no more, but for those that store ({@link Stowage}) and the {@link GalleyCounterBlock}. */
public class FloorPieceBlock extends HorizontalDirectionalBlock implements IWrenchable {
    public static final MapCodec<FloorPieceBlock> CODEC = RecordCodecBuilder.mapCodec(of -> of.group(ExtraCodecs.intRange(1, 16).fieldOf("depth").forGetter(piece -> piece.depth),
            ExtraCodecs.intRange(1, 16).fieldOf("height").forGetter(piece -> piece.height), propertiesCodec()).apply(of, FloorPieceBlock::new));

    private final int depth;
    private final int height;
    private final Map<Direction, VoxelShape> shapes;

    /**
     * @param depth  how far it comes out from its back, in sixteenths
     * @param height how high it is, in sixteenths
     */
    public FloorPieceBlock(int depth, int height, Properties properties) {
        super(properties);
        this.depth = depth;
        this.height = height;
        this.shapes = eachWay(Block.box(0, 0, 16 - depth, 16, height, 16));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    /** {@code north}, the shape of a piece whose front is to the north, for each way it can look. */
    protected static Map<Direction, VoxelShape> eachWay(VoxelShape north) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        Direction.Plane.HORIZONTAL.forEach(facing -> shapes.put(facing, Turns.turn(north, Turns.to(facing))));
        return shapes;
    }

    @Override
    protected MapCodec<? extends FloorPieceBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
}
