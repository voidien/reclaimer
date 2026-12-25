package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A table. Tables side by side are one long one: no rail where they meet, and legs only at the corners that stand alone. Use an item on its top and
 * one of it lies there for all to see ({@link TableBlockEntity}); an empty hand takes it back. Sneak to set a block on it instead.
 */
public class TableBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<TableBlock> CODEC = simpleCodec(TableBlock::new);
    /** Whether the table on that side is one with this one. */
    public static final Map<Direction, BooleanProperty> JOINS = Map.of(Direction.NORTH, PipeBlock.NORTH, Direction.EAST, PipeBlock.EAST, Direction.SOUTH, PipeBlock.SOUTH, Direction.WEST, PipeBlock.WEST);
    /** How high its top is, in sixteenths. */
    public static final int TOP = 14;
    private final Map<BlockState, VoxelShape> shapes;

    public TableBlock(Properties properties) {
        super(properties);
        BlockState alone = stateDefinition.any();
        for (BooleanProperty join : JOINS.values()) {
            alone = alone.setValue(join, false);
        }
        registerDefaultState(alone);
        shapes = getShapeForEachState(TableBlock::shape);
    }

    private static VoxelShape shape(BlockState state) {
        VoxelShape shape = Block.box(0, 12, 0, 16, TOP, 16);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (leg(state, side)) {
                int x = side == Direction.NORTH || side == Direction.WEST ? 1 : 13;
                int z = side == Direction.NORTH || side == Direction.EAST ? 1 : 13;
                shape = Shapes.or(shape, Block.box(x, 0, z, x + 2, 12, z + 2));
            }
        }
        return shape;
    }

    /** Whether it has the leg at the corner to the left of {@code side}, seen from the table's middle: one where no table meets it on either side. */
    public static boolean leg(BlockState state, Direction side) {
        return !state.getValue(JOINS.get(side)) && !state.getValue(JOINS.get(side.getCounterClockWise()));
    }

    @Override
    protected MapCodec<TableBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PipeBlock.NORTH, PipeBlock.EAST, PipeBlock.SOUTH, PipeBlock.WEST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = state.setValue(JOINS.get(side), context.getLevel().getBlockState(context.getClickedPos().relative(side)).is(this));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return side.getAxis().isVertical() ? state : state.setValue(JOINS.get(side), neighbour.is(this));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(JOINS.get(rotation.rotate(side)), state.getValue(JOINS.get(side)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(JOINS.get(mirror.mirror(side)), state.getValue(JOINS.get(side)));
        }
        return turned;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TableBlockEntity(pos, state);
    }

    /** One of what is in hand goes on the top. A full table takes no more, and keeps a block in hand from being set down on what lies there. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || hit.getDirection() != Direction.UP || !(level.getBlockEntity(pos) instanceof TableBlockEntity table)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!table.item().isEmpty()) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            table.lay(stack.consumeAndReturn(1, player), player.getYRot());
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof TableBlockEntity table) || table.item().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemHandlerHelper.giveItemToPlayer(player, table.take());
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7f, 1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof TableBlockEntity table) {
            table.dropKept(level);
            ItemStack lying = table.take();
            if (!lying.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, lying));
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
