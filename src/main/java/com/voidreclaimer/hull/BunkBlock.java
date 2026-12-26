package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.BunkBlockEntity;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Half a bunk, its long side to whoever set it down. The first is a head, with a pillow; one set down to the right of a head is its foot, and one to the
 * right of a foot is the head of the next, so a row of them is a row of beds. A click lies down in the bed
 * either half is of, and gets up again ({@link BunkBlockEntity}). Nobody sleeps in one: no night is skipped, and nobody comes back to life there.
 */
public class BunkBlock extends FloorPieceBlock implements EntityBlock {
    public static final MapCodec<BunkBlock> CODEC = simpleCodec(BunkBlock::new);
    /** Whether it is the half with the pillow. */
    public static final BooleanProperty HEAD = BooleanProperty.create("head");
    /** How high the mattress is over the bottom, in blocks: where someone getting up stands ({@link com.voidreclaimer.ship.HelmSeat#dismountSpot}). */
    public static final double BASE_TOP = 9.0 / 16.0;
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

    /** A block in hand is set down against it, as against any hull piece; anything else lies down. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof BlockItem ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BunkBlockEntity bunk) {
            Component told = bunk.click(player);
            if (told != null) {
                player.displayClientMessage(told, true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BunkBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || !state.getValue(HEAD) || type != ModBlockEntities.BUNK.get() ? null
                : (at, pos, now, entity) -> BunkBlockEntity.serverTick(at, pos, now, (BunkBlockEntity) entity);
    }

    /** In a mirror the left is the right, so the two halves of a bed change places. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : super.mirror(state, mirror).cycle(HEAD);
    }
}
