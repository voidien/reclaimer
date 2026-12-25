package com.voidreclaimer.shipcam;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.control.ReadoutClick;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.FrameLook;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import javax.annotation.Nullable;
import org.joml.Vector3d;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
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

    /** How far the picture is out of the middle of its block, toward its viewer: half a block for a whole one. */
    protected float faceDepth() {
        return 0.5f;
    }

    /** {@link #faceDepth} of a screen in {@code state}, for the renderers. */
    public static float depth(BlockState state) {
        return state.getBlock() instanceof VideoScreenBlock screen ? screen.faceDepth() : 0.5f;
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
     * Placed by a player, it lies by the player's own frame (the owner's idea {@code n1217h-idea-screen-own-frame}), where their up is
     * their hold's (mag boots on a ship's wall or ceiling) or else the frame's: looking down more steeply than {@link #FLAT_PITCH} it
     * lies on their floor, its up edge the way they look, as a map on a table in front of them; looking up as steeply, it hangs on their
     * ceiling, its up edge toward them, which is the top of their view looking up; else it stands on the wall ahead, facing them
     * ({@link ScreenPlane#outByLook}, {@link ScreenPlane#hanging}). By the look, not the face clicked, so a wall is built up by clicking
     * the top of the screen below, as CC monitors are. A sneaking player places it by the face clicked instead (the owner's answer to
     * {@code n1217h-camscreen-place-by-look}): on the top of a block it lies on a floor, under one it hangs on a ceiling, on a side it
     * stands on that wall facing out of it; a floor's or a ceiling's up edge still comes from the look, as above. All in the frame of the
     * ship the clicked block is on (the world's for none), so a deck tilted or rolled gets the screen its crew means.
     */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }
        ScreenPlane.Hanging hanging = hanging(context, player, player.isSecondaryUseActive());
        return defaultBlockState().setValue(FACE, hanging.face()).setValue(FACING, hanging.facing());
    }

    /** How a flat thing {@code player} sets down hangs: {@code byFace}, out of the face clicked, else by the player's look; its up edge by the look either way. */
    public static ScreenPlane.Hanging hanging(BlockPlaceContext context, Player player, boolean byFace) {
        SubLevel ship = Ships.shipAt(context.getLevel(), context.getClickedPos());
        Vec3 view = inFrame(ship, player.getViewVector(1.0f));
        Vec3 viewTop = inFrame(ship, viewTopInWorld(player));
        Vec3 worldUp = Holds.worldUp(player);
        Direction up = worldUp == null ? Direction.UP : Direction.getNearest(inFrame(ship, worldUp));
        Direction out = byFace ? context.getClickedFace()
                : ScreenPlane.outByLook(view, up, Math.sin(Math.toRadians(FLAT_PITCH)));
        return ScreenPlane.hanging(out, view, up, viewTop);
    }

    /** {@code world}, a way in the world, in the frame of {@code ship} (the world's own for none). */
    static Vec3 inFrame(@Nullable SubLevel ship, Vec3 world) {
        return ship == null ? world : ship.logicalPose().transformNormalInverse(world);
    }

    /**
     * The top of {@code player}'s view in the world: a held player's from its look in its hold's frame ({@link FrameLook#viewUp}), as
     * its camera rolls to it; any other's vanilla's, square to its look and up at a level one.
     */
    static Vec3 viewTopInWorld(Player player) {
        Hold hold = Holds.of(player);
        Pose3dc pose = hold == null || hold.look == null ? null : Holds.pose(player.level(), hold.ship);
        if (pose == null) {
            return player.getUpVector(1.0f);
        }
        Vec3 top = FrameLook.viewUp(Holds.lookBasis(hold), hold.look.yaw(), hold.look.pitch());
        Vector3d world = pose.orientation().transform(new Vector3d(top.x, top.y, top.z));
        return new Vec3(world.x, world.y, world.z);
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

    /** On the server only: a joined screen's bottom-left screen lets a stopped computer's scene go ({@code cam-screen-display}). */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, com.voidreclaimer.registry.ModBlockEntities.VIDEO_SCREEN.get(),
                VideoScreenBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof VideoScreenBlockEntity screen) {
            player.displayClientMessage(screen.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
