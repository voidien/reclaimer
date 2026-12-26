package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Sliding Hatch: a steel panel across the middle of its block, on any face (the owner's answers of 2026-11-04), that slides aside into
 * the frame. Touching hatches of one kind across the same {@link #AXIS} and sliding the same way join into one door ({@link SlidingHatches}), up to
 * 16 x 16; a computer may open it partway and set its speed. {@link #OPEN} says whether this block lets things through: open, it is
 * empty, so a ship can pass. Shut and still, its door is drawn in the chunk mesh like any block; moving or open, by its block entity's
 * renderer, which slides the panel ({@link HatchMesh}).
 */
public class SlidingHatchBlock extends BaseEntityBlock {
    public static final MapCodec<SlidingHatchBlock> CODEC = RecordCodecBuilder.mapCodec(of -> of.group(ExtraCodecs.intRange(1, 16).fieldOf("thickness").forGetter(hatch -> hatch.thickness),
            propertiesCodec()).apply(of, SlidingHatchBlock::new));
    /** The axis the panel lies across: a hatch on a floor is across Y. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    /** The way it slides open: never along {@link #AXIS}. */
    public static final DirectionProperty SLIDE = DirectionProperty.create("slide");
    /** Whether this block lets things through: in a door open partway, only the blocks its panels have cleared. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** A redstone signal at this block; one powered block holds its whole door open. */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** How thick a Sliding Hatch and an iris are, in sixteenths. */
    public static final int THIN = 4;
    private static final Map<Direction.Axis, VoxelShape> THIN_PANELS = panels(THIN);

    private final int thickness;
    private final Map<Direction.Axis, VoxelShape> panels;

    /** @param thickness how thick its panel is, in sixteenths, across the middle of its block */
    public SlidingHatchBlock(int thickness, Properties properties) {
        super(properties);
        this.thickness = thickness;
        this.panels = panels(thickness);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(SLIDE, Direction.EAST).setValue(OPEN, false)
                .setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends SlidingHatchBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, SLIDE, OPEN, POWERED);
    }

    /**
     * Its door, all of {@code door}, is about to set off or was changed: for a kind that has something to look up first.
     *
     * @param fromShut whether it was shut and still until now
     */
    void settingOff(Level level, java.util.List<BlockPos> door, boolean fromShut) {}

    /** A thin panel shut: 4 px across the middle. */
    public static VoxelShape panel(Direction.Axis axis) {
        return THIN_PANELS.get(axis);
    }

    private static Map<Direction.Axis, VoxelShape> panels(int thickness) {
        double from = 8 - thickness / 2.0;
        double to = 8 + thickness / 2.0;
        return Map.of(Direction.Axis.X, Block.box(from, 0, 0, to, 16, 16), Direction.Axis.Y, Block.box(0, from, 0, 16, to, 16), Direction.Axis.Z, Block.box(0, 0, from, 16, 16, to));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Open, a hand still finds it to shut it (the look ray reads this outline; hatch-open-clickable); what passes through reads the
        // collision shape, empty while open.
        return panels.get(state.getValue(AXIS));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : panels.get(state.getValue(AXIS));
    }

    /** Its frame can still be hit, opened or broken while it is open, though nothing collides with it. */
    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return panels.get(state.getValue(AXIS));
    }

    /**
     * A model, so the chunk mesh draws a shut, still door (the owner's answer of 2026-12-01, row n1201d-perf-hatch-mesh); its model
     * draws the panel only when its block entity says so ({@link HatchMesh}), and its renderer draws it the rest of the time.
     */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * In the chunk mesh, a shut door's panels hide the edges they share, as one plate does: only between blocks of one door (touching,
     * across the same axis, sliding the same way), neither letting things through. The renderer of a moving door draws every edge.
     */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction direction) {
        Direction.Axis axis = state.getValue(AXIS);
        return adjacent.is(this) && direction.getAxis() != axis && adjacent.getValue(AXIS) == axis && adjacent.getValue(SLIDE) == state.getValue(SLIDE)
                && !state.getValue(OPEN) && !adjacent.getValue(OPEN) || super.skipRendering(state, adjacent, direction);
    }

    /**
     * Across the way the player looks. It slides as a touching hatch across the same axis does, so a door built block by block joins;
     * alone, it slides toward the block it was placed against, into the wall.
     */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getNearestLookingDirection().getAxis();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction slide = null;
        for (Direction direction : Direction.values()) {
            BlockState next = level.getBlockState(pos.relative(direction));
            if (direction.getAxis() != axis && next.is(this) && next.getValue(AXIS) == axis) {
                slide = next.getValue(SLIDE);
                break;
            }
        }
        if (slide == null) {
            Direction against = context.getClickedFace().getOpposite();
            slide = against.getAxis() != axis ? against : firstBeside(context, axis);
        }
        return defaultBlockState().setValue(AXIS, axis).setValue(SLIDE, slide).setValue(POWERED, level.hasNeighborSignal(pos));
    }

    /** Placed into a door, it takes up the door's place, or opens with it if a signal holds it. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        if (!level.isClientSide()) {
            SlidingHatches.settle(level, pos, true, true);
        }
    }

    /** Taken out of a door, the rest of it works out its new width. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        super.onRemove(state, level, pos, newState, moving);
        if (level.isClientSide() || newState.is(this)) {
            return;
        }
        Direction.Axis axis = state.getValue(AXIS);
        for (Direction direction : Direction.values()) {
            BlockPos next = pos.relative(direction);
            BlockState neighbour = level.getBlockState(next);
            if (direction.getAxis() != axis && neighbour.is(this) && neighbour.getValue(AXIS) == axis && neighbour.getValue(SLIDE) == state.getValue(SLIDE)) {
                SlidingHatches.settle(level, next, false, !moving);
            }
        }
    }

    private static Direction firstBeside(BlockPlaceContext context, Direction.Axis axis) {
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis() != axis) {
                return direction;
            }
        }
        return axis == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            SlidingHatches.setOpen(level, pos, SlidingHatches.target(level, pos) <= 0f, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide()) {
            return;
        }
        boolean signal = level.hasNeighborSignal(pos);
        if (signal != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
            SlidingHatches.followRedstone(level, pos);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SlidingHatchBlockEntity(pos, state);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return state.getValue(OPEN);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction.Axis axis = state.getValue(AXIS);
        Direction.Axis turned = axis == Direction.Axis.Y || rotation == Rotation.NONE || rotation == Rotation.CLOCKWISE_180 ? axis
                : axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        return state.setValue(AXIS, turned).setValue(SLIDE, rotation.rotate(state.getValue(SLIDE)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(SLIDE, mirror.mirror(state.getValue(SLIDE)));
    }
}
