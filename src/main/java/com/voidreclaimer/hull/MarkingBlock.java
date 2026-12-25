package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.registry.ModBlocks;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Paint on a flat side of any block (the owner's answers n1225d-marks, 2026-12-25): a line, an arrow, a number or letter, a warning sign or a part of a
 * landing circle, on a thin sheet that stops nothing. The state has the face it is on and which way up it lies, so it turns with a ship; what it shows
 * and its colour are the {@link MarkingBlockEntity}'s, for as states they would be over forty thousand. On a wall it is upright; on a floor its top is
 * away from whoever puts it on, and on a ceiling as they read it looking up. A line goes on from the ones beside it ({@link Marking#join}). Like trim, it stays where it is when the
 * block it is on goes: nothing pops off into space.
 */
public class MarkingBlock extends BaseEntityBlock implements IWrenchable, TransformableBlock {
    public static final MapCodec<MarkingBlock> CODEC = simpleCodec(MarkingBlock::new);
    /** Away from the face it is on. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Quarter turns clockwise, seen from in front, from lying with its top to the {@link OnFace} north. */
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 3);
    /** Whether a mirror turned it round: its left is its right. */
    public static final BooleanProperty FLIPPED = BooleanProperty.create("flipped");
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            SHAPES.put(facing, Shapes.create(OnFace.turned(facing, new AABB(0, 0, 0, 1, 1 / 16.0, 1))));
        }
    }

    public MarkingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(TURN, 0).setValue(FLIPPED, false));
    }

    @Override
    protected MapCodec<? extends MarkingBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TURN, FLIPPED);
    }

    /** Where {@code side}, a quarter turn a step clockwise from its top, points in the world. */
    public static Direction side(BlockState state, int side) {
        return Lying.of(state).side(side);
    }

    /** The way to the right of what it shows, as its texture has it: a flipped one's is its left. */
    public static Direction right(BlockState state) {
        return Lying.of(state).right();
    }

    @Nullable
    private static MarkingBlockEntity at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MarkingBlockEntity marking ? marking : null;
    }

    /** The sheets that face {@code facing}, for {@link PaintedFace}. */
    static PaintedFace.Near near(Level level, Direction facing) {
        return pos -> level.isLoaded(pos) && at(level, pos) instanceof MarkingBlockEntity there && there.lies().facing() == facing ? there : null;
    }

    /** {@code marking} on the face {@code state} is on at {@code pos}, joined to its like beside it, else turned as {@code asked}. */
    static BlockState joined(BlockState state, Level level, BlockPos pos, Marking marking, int asked) {
        Direction facing = state.getValue(FACING);
        return PaintedFace.lie(pos, facing, marking, asked, near(level, facing)).in(state);
    }

    /** How {@code picked} lies once a click with it has painted over the marking {@code state}. */
    static BlockState over(BlockState state, Level level, UseOnContext click, Marking picked) {
        return joined(state, level, click.getClickedPos(), picked, picked.asked(state.getValue(FACING), click.getHorizontalDirection()));
    }

    /** On the flat side of a block, the whole of it; null on any other. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockPos on = pos.relative(facing.getOpposite());
        if (!Block.isFaceFull(level.getBlockState(on).getShape(level, on), facing)) {
            return null;
        }
        Marking marking = context.getPlayer() == null ? Marking.plainLine(level.registryAccess()) : MarkingChoice.of(context.getPlayer());
        return joined(defaultBlockState().setValue(FACING, facing), level, pos, marking, marking.asked(facing, context.getHorizontalDirection()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        MarkingBlockEntity marking = at(level, pos);
        if (marking != null && placer instanceof Player player) {
            marking.show(MarkingChoice.of(player));
        }
    }

    /**
     * Puts {@code to} at {@code pos}, on the block {@code on} of it, or over the marking that is there, for {@code by}, who looks along {@code look}: what
     * a turtle does. In {@code dye}, or as a hand would leave it without one. Null when it is done, else why nothing changed.
     */
    @Nullable
    public static String paint(ServerPlayer by, ServerLevel level, BlockPos pos, Direction on, Direction look, Marking to, @Nullable DyeColor dye) {
        if (dye != null && !to.dyed()) {
            return "This marking takes no color";
        }
        if (!MayBuild.at(by, level, pos)) {
            return "Not allowed to build here";
        }
        BlockState state = level.getBlockState(pos);
        MarkingBlockEntity marking = at(level, pos);
        if (marking == null) {
            BlockPos behind = pos.relative(on);
            if (!state.canBeReplaced()) {
                return "No room for a marking";
            }
            if (!Block.isFaceFull(level.getBlockState(behind).getShape(level, behind), on.getOpposite())) {
                return "No flat side to paint";
            }
            state = ModBlocks.MARKING.get().defaultBlockState().setValue(FACING, on.getOpposite());
        } else if (marking.savedName().equals(to.name()) && (dye == null || marking.color() == dye)) {
            return "It shows that already";
        }
        Direction facing = state.getValue(FACING);
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        if (marking == null || !marking.marking().equals(to)) {
            level.setBlock(pos, joined(state, level, pos, to, to.asked(facing, look)), Block.UPDATE_ALL);
        }
        // The place event asks a claim mod, over a marking that is there too: before the look changes, for that may take in a whole circle.
        if (EventHooks.onBlockPlace(by, before, facing)) {
            before.restore();
            return "Not allowed to build here";
        }
        marking = at(level, pos);
        if (marking == null) {
            return "No room for a marking";
        }
        if (!marking.savedName().equals(to.name())) {
            marking.show(to);
        }
        if (dye != null) {
            marking.dye(dye);
        }
        level.playSound(null, pos, SoundEvents.INK_SAC_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        return null;
    }

    /** A dye colours it, the whole of a landing circle at once; another marking in hand paints over it for nothing. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        MarkingBlockEntity marking = at(level, pos);
        if (marking == null || !player.mayBuild()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        DyeColor dye = DyeColor.getColor(stack);
        Marking picked = stack.getItem() instanceof MarkingItem ? MarkingChoice.of(player) : null;
        if (dye != null ? !marking.marking().dyed() || marking.color() == dye : picked == null || picked.equals(marking.marking())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            if (dye != null) {
                marking.dye(dye);
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                stack.consume(1, player);
            } else {
                level.setBlock(pos, over(state, level, new UseOnContext(player, hand, hit), picked), Block.UPDATE_ALL);
                marking.show(picked);
                level.playSound(null, pos, SoundEvents.INK_SAC_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A wrench turns it a quarter, but not one of a circle's several; sneaking, it takes it off. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        MarkingBlockEntity marking = at(context.getLevel(), context.getClickedPos());
        return marking != null && marking.ring().wide() > 1 ? InteractionResult.PASS : IWrenchable.super.onWrenched(state, context);
    }

    /** A quarter turn clockwise, whichever side the wrench is on. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return state.cycle(TURN);
    }

    /** {@code state}, of a block with these properties, with all its ways turned by {@code move}. */
    static BlockState moved(BlockState state, UnaryOperator<Direction> move) {
        Direction facing = move.apply(state.getValue(FACING));
        return state.setValue(FACING, facing).setValue(TURN, OnFace.turnTo(facing, move.apply(side(state, 0))));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return moved(state, rotation::rotate);
    }

    static BlockState mirrored(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : moved(state, mirror::mirror).cycle(FLIPPED);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirrored(state, mirror);
    }

    /** As a contraption leaves it that stops turned, tipped over too: Create by itself would turn the face it is on, and not which way up it lies there. */
    static BlockState transformed(BlockState state, StructureTransform transform) {
        BlockState now = transform.mirror == null ? state : mirrored(state, transform.mirror);
        return transform.rotationAxis == null ? now : moved(now, transform::rotateFacing);
    }

    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        return transformed(state, transform);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MarkingBlockEntity(pos, state);
    }
}
