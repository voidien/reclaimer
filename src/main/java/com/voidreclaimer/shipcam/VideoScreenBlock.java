package com.voidreclaimer.shipcam;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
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
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Video Screen (ship cameras PR 4, {@code cam-screen}): a plain screen block, its picture on one face. On a wall ({@link #FACE} WALL)
 * the picture faces {@link #FACING}, toward the player who placed it; on a floor or a ceiling (cam-screen-six-faces, the owner's
 * {@code n1217d-camscreen-facing}) it faces up or down and {@link #FACING} is the way its up edge points, set so it reads the right way
 * round for the player who placed it ({@link #getStateForPlacement}; the plane's maths: {@link ScreenPlane}). Screens placed side by side in one plane, facing the same way, join into one picture up to 8 by 6 ({@link ScreenJoin},
 * {@link ScreenRules}); the joined screen shows one camera, its feed, set by a Feed Card or a computer. It needs no power. Until the
 * plan's PR 5 brings the video, the picture says only which camera it shows, or "no feed".
 */
public class VideoScreenBlock extends BaseEntityBlock {
    public static final MapCodec<VideoScreenBlock> CODEC = simpleCodec(VideoScreenBlock::new);
    /** On a wall, the way its picture faces; on a floor or a ceiling, the way its picture's up edge points. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Where it hangs: WALL (the default, so a screen saved before floors and ceilings loads as it was), FLOOR (faces up) or CEILING. */
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;
    /** How steeply, in degrees, a player looks down (or up) for a placed screen to lie on a floor (or hang on a ceiling), as CC monitors do. */
    static final float FLAT_PITCH = 66.5f;
    /** How long after a neighbour changes a screen looks whether its joined screen still stands whole ({@link ScreenJoin#check}). */
    private static final int CHECK_DELAY = 2;

    public VideoScreenBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL));
    }

    /** The way to the right of a viewer in front of a screen in {@code state}: the way its columns count. */
    public static Direction right(BlockState state) {
        return ScreenPlane.right(state.getValue(FACE), state.getValue(FACING));
    }

    /** The way the picture's up edge points for a screen in {@code state}: the way its rows count. */
    public static Direction up(BlockState state) {
        return ScreenPlane.up(state.getValue(FACE), state.getValue(FACING));
    }

    /** The way out of the picture of a screen in {@code state}, toward its viewer. */
    public static Direction out(BlockState state) {
        return ScreenPlane.out(state.getValue(FACE), state.getValue(FACING));
    }

    @Override
    protected MapCodec<? extends VideoScreenBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }

    /**
     * Placed by a player looking down more steeply than {@link #FLAT_PITCH}, it lies on a floor, its up edge the way they look, as a map on
     * a table in front of them; looking up as steeply, it hangs on a ceiling, its up edge toward them, which is the top of their view
     * looking up; else it stands on a wall facing them. By the look, not the face clicked, so a wall is built up by clicking the top of
     * the screen below, as CC monitors are. A sneaking player places it by the face clicked instead (the owner's answer to
     * {@code n1217h-camscreen-place-by-look}): on the top of a block it lies on a floor, under one it hangs on a ceiling, on a side it
     * stands on that wall facing out of it; a floor's or a ceiling's up edge still comes from the look, as above.
     */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction look = context.getHorizontalDirection();
        AttachFace face;
        Direction wall = look.getOpposite();
        Player player = context.getPlayer();
        if (player != null && player.isSecondaryUseActive()) {
            Direction clicked = context.getClickedFace();
            face = clicked == Direction.UP ? AttachFace.FLOOR : clicked == Direction.DOWN ? AttachFace.CEILING : AttachFace.WALL;
            if (face == AttachFace.WALL) {
                wall = clicked;
            }
        } else {
            float pitch = pitchInFrame(context);
            face = pitch > FLAT_PITCH ? AttachFace.FLOOR : pitch < -FLAT_PITCH ? AttachFace.CEILING : AttachFace.WALL;
        }
        return switch (face) {
            case FLOOR -> defaultBlockState().setValue(FACE, AttachFace.FLOOR).setValue(FACING, look);
            case CEILING -> defaultBlockState().setValue(FACE, AttachFace.CEILING).setValue(FACING, look.getOpposite());
            case WALL -> defaultBlockState().setValue(FACING, wall);
        };
    }

    /**
     * How far down {@code context}'s player looks, in degrees, in the frame of the ship the clicked block is on (the world's for none):
     * Sable already turns {@link BlockPlaceContext#getHorizontalDirection} into that frame, so floor, wall or ceiling is chosen in the
     * same frame as the up edge, and a deck tilted or rolled gets the screen its crew means.
     */
    static float pitchInFrame(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return 0;
        }
        Vec3 view = player.getViewVector(1.0f);
        SubLevel ship = Ships.shipAt(context.getLevel(), context.getClickedPos());
        if (ship != null) {
            view = ship.logicalPose().transformNormalInverse(view);
        }
        return (float) Math.toDegrees(Math.asin(Mth.clamp(-view.y, -1.0, 1.0)));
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
        if (!level.isClientSide() && direction.getAxis() != out(state).getAxis()) {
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
