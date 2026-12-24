package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Thin strips of metal on a face of a hull (n1222b-q-details): one block holds up to six {@link TrimLine lines}, each one strip. A click near an
 * edge of the face puts one along that edge, a click nearer the middle one across it; a wrench takes the one it points at. It is only a look: it
 * stops nothing and joins nothing.
 */
public class TrimBlock extends Block implements IWrenchable, SpecialBlockItemRequirement {
    public static final MapCodec<TrimBlock> CODEC = simpleCodec(TrimBlock::new);
    /** Away from the face it is on. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private final Map<Integer, VoxelShape> shapes = new ConcurrentHashMap<>();

    public TrimBlock(Properties properties) {
        super(properties);
        registerDefaultState(with(bare(defaultBlockState()).setValue(FACING, Direction.UP), TrimLine.ACROSS));
    }

    @Override
    protected MapCodec<? extends TrimBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        for (TrimLine line : TrimLine.values()) {
            builder.add(line.property());
        }
    }

    private static BlockState bare(BlockState state) {
        for (TrimLine line : TrimLine.values()) {
            state = state.setValue(line.property(), false);
        }
        return state;
    }

    private static BlockState with(BlockState state, TrimLine line) {
        return state.setValue(line.property(), true);
    }

    /** How many strips it has: what it cost and what it gives back. */
    public static int lines(BlockState state) {
        int lines = 0;
        for (TrimLine line : TrimLine.values()) {
            lines += state.getValue(line.property()) ? 1 : 0;
        }
        return lines;
    }

    private static TrimLine aimedAt(Direction facing, BlockPos pos, Vec3 at) {
        Vec3 on = OnFace.local(facing, pos, at);
        return TrimLine.at(on.x, on.z);
    }

    /** The line this click adds to the strips already there; null when that one is there, or it is no click with their own item. */
    @Nullable
    private TrimLine added(BlockState there, BlockPlaceContext context) {
        if (!there.is(this) || !context.getItemInHand().is(asItem())) {
            return null;
        }
        TrimLine line = aimedAt(there.getValue(FACING), context.getClickedPos(), context.getClickLocation());
        return there.getValue(line.property()) ? null : line;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return added(state, context) != null;
    }

    /** One strip where the click was: beside those already on that face, or the first there. None on a strip, which is no face to put one on. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        BlockState there = context.getLevel().getBlockState(pos);
        TrimLine line = added(there, context);
        if (line != null) {
            return with(there, line);
        }
        Direction facing = context.getClickedFace();
        if (there.is(this) || context.getLevel().getBlockState(pos.relative(facing.getOpposite())).getBlock() instanceof TrimBlock) {
            return null;
        }
        return with(bare(defaultBlockState()).setValue(FACING, facing), aimedAt(facing, pos, context.getClickLocation()));
    }

    /** The edges a click with a strip in hand would add, as the client outlines them. */
    public VoxelShape next(BlockState placed, BlockState there) {
        BlockState only = bare(placed);
        for (TrimLine line : TrimLine.values()) {
            if (placed.getValue(line.property()) && !(there.is(this) && there.getValue(line.property()))) {
                only = with(only, line);
            }
        }
        return shape(only);
    }

    /** How far a line of it stands off the face, in sixteenths. */
    protected int height() {
        return 1;
    }

    private VoxelShape shape(BlockState state) {
        int key = state.getValue(FACING).ordinal();
        for (TrimLine line : TrimLine.values()) {
            key = key * 2 + (state.getValue(line.property()) ? 1 : 0);
        }
        return shapes.computeIfAbsent(key, k -> {
            VoxelShape shape = Shapes.empty();
            for (TrimLine line : TrimLine.values()) {
                if (state.getValue(line.property())) {
                    shape = Shapes.or(shape, Shapes.create(OnFace.turned(state.getValue(FACING), line.floor(height()))));
                }
            }
            return shape;
        });
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }

    /** A wrench takes the strip it points at; the last one takes the block with it, as a sneaking wrench does. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        TrimLine line = aimedAt(state.getValue(FACING), context.getClickedPos(), context.getClickLocation());
        if (!state.getValue(line.property())) {
            return InteractionResult.PASS;
        }
        if (lines(state) == 1) {
            return onSneakWrenched(state, context);
        }
        Level level = context.getLevel();
        if (!level.isClientSide) {
            level.setBlockAndUpdate(context.getClickedPos(), state.setValue(line.property(), false));
            Player player = context.getPlayer();
            if (player != null && !player.isCreative()) {
                player.getInventory().placeItemBackInInventory(new ItemStack(this));
            }
            IWrenchable.playRemoveSound(level, context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, new ItemStack(this, lines(state)));
    }

    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        Direction from = state.getValue(FACING);
        Direction to = turn.apply(from);
        BlockState out = bare(state).setValue(FACING, to);
        for (TrimLine line : TrimLine.values()) {
            if (state.getValue(line.property())) {
                out = with(out, line.turned(from, to, turn));
            }
        }
        return out;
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
