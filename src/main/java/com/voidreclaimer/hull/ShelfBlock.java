package com.voidreclaimer.hull;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A piece on a wall that shows what is put on it (the owner's pick of 2026-12-25): the Wall Shelf, whose things stand on two boards, and the Tool Hooks,
 * whose things hang on four pegs. Use an item on a place and the whole stack is there for all to see ({@link ShelfBlockEntity}); an empty hand takes it back. Sneak
 * to set a block down instead.
 */
public class ShelfBlock extends Block implements EntityBlock, IWrenchable {
    /** Away from its wall. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /**
     * Where its things are. Lengths are in sixteenths of a block.
     *
     * @param columns how many side by side
     * @param rows    how many above each other
     * @param deep    how far it stands off its wall
     * @param size    how big a thing is drawn
     * @param lowest  how high the middle of the lowest row is
     * @param apart   how much higher each row is than the one below it
     * @param off     how far a thing's middle is from the wall
     */
    public record Layout(int columns, int rows, int deep, float size, float lowest, float apart, float off) {
        public static final Layout SHELF = new Layout(3, 2, 8, 5, 3.52f, 8, 4);
        public static final Layout HOOKS = new Layout(2, 2, 4, 6.5f, 3.9f, 7, 2.4f);

        public int places() {
            return columns * rows;
        }

        /** The place at {@code across} from its left, as one who faces it sees it, and {@code up} from its foot, both 0 to 1: the first is at the top left. */
        public int place(double across, double up) {
            int column = Mth.clamp((int) Math.floor(across * columns), 0, columns - 1);
            int row = Mth.clamp((int) Math.floor((1 - up) * rows), 0, rows - 1);
            return row * columns + column;
        }

        /** How far the middle of {@code place} is from its left, 0 to 1. */
        public float across(int place) {
            return (place % columns + 0.5f) / columns;
        }

        /** How high the middle of {@code place} is, in blocks. */
        public float up(int place) {
            return (lowest + apart * (rows - 1 - place / columns)) / 16;
        }
    }

    private final Layout layout;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    public ShelfBlock(Layout layout, Properties properties) {
        super(properties);
        this.layout = layout;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            shapes.put(facing, Shapes.create(OnFace.turned(facing, new AABB(0, 0, 0, 1, layout.deep / 16.0, 1))));
        }
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public Layout layout() {
        return layout;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** On the wall clicked; on a floor or a ceiling, toward the player, as if on the wall behind it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    /** The wrench turns it a quarter round, whichever side it is on: it stands on a wall only. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return state.setValue(FACING, state.getValue(FACING).getClockWise());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShelfBlockEntity(pos, state);
    }

    /** The place {@code hit} is on. */
    int place(BlockState state, BlockPos pos, BlockHitResult hit) {
        // The right of one who faces it.
        Direction right = state.getValue(FACING).getCounterClockWise();
        Vec3 at = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        return layout.place(0.5 + at.x * right.getStepX() + at.z * right.getStepZ(), 0.5 + at.y);
    }

    /**
     * What is in hand goes on the place clicked, the whole stack or as much as fits beside more of the same. A place with another thing takes nothing, and
     * keeps a block in hand from being set down before it.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        int place = place(state, pos, hit);
        ItemStack there = shelf.item(place);
        int goes = there.isEmpty() ? stack.getCount() : ItemStack.isSameItemSameComponents(there, stack) ? Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount()) : 0;
        if (goes <= 0) {
            return ItemInteractionResult.CONSUME;
        }
        if (!level.isClientSide()) {
            shelf.put(place, stack.copyWithCount(there.getCount() + goes));
            stack.consume(goes, player);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int place = place(state, pos, hit);
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf) || shelf.item(place).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemHandlerHelper.giveItemToPlayer(player, shelf.take(place));
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7f, 1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf) {
            shelf.drop(level);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
