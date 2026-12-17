package com.voidreclaimer.shipcam;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Video Screen (ship cameras PR 4, {@code cam-screen}): a plain screen block, its picture on the face {@link #FACING} the player who
 * placed it. Screens placed side by side in one plane, facing the same way, join into one picture up to 8 by 6 ({@link ScreenJoin},
 * {@link ScreenRules}); the joined screen shows one camera, its feed, set by a Feed Card or a computer. It needs no power. Until the
 * plan's PR 5 brings the video, the picture says only which camera it shows, or "no feed".
 */
public class VideoScreenBlock extends BaseEntityBlock {
    public static final MapCodec<VideoScreenBlock> CODEC = simpleCodec(VideoScreenBlock::new);
    /** The way its picture faces: toward the player who placed it. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** How long after a neighbour changes a screen looks whether its joined screen still stands whole ({@link ScreenJoin#check}). */
    private static final int CHECK_DELAY = 2;

    public VideoScreenBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** The way to the right of a viewer in front of a screen in {@code state}: the way its columns count. */
    public static Direction right(BlockState state) {
        return state.getValue(FACING).getCounterClockWise();
    }

    @Override
    protected MapCodec<? extends VideoScreenBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** Placed by a player: it joins the screens beside it ({@link ScreenJoin#placed}). */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof VideoScreenBlockEntity screen) {
            ScreenJoin.placed(screen);
        }
    }

    /**
     * Broken: the rest of its joined screen comes apart into rectangles ({@link ScreenJoin#removed}). Moved as a piston moves a block (Sable
     * lifting it into a ship, or setting it down, copies it and clears the old place so), it is left as it is: the copy keeps its place.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !movedByPiston && !level.isClientSide()
                && level.getBlockEntity(pos) instanceof VideoScreenBlockEntity screen) {
            ScreenJoin.removed(level, pos, screen);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** A neighbour in its plane changed: it looks a moment later whether its joined screen still stands whole ({@link ScreenJoin#check}). */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (!level.isClientSide() && direction.getAxis() != state.getValue(FACING).getAxis()) {
            level.scheduleTick(pos, this, CHECK_DELAY);
        }
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ScreenJoin.check(level, pos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VideoScreenBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof VideoScreenBlockEntity screen) {
            player.displayClientMessage(screen.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
