package com.voidreclaimer.fabricator;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsInputHandler;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Storage Label (the owner's answers of 2026-12-21, storage sorting): a thin plate on any face of a container, with Create's own filter
 * slot saying what the container is for and an overflow mark a wrench flips. {@link #FACING} points away from what it is fixed to, so the
 * container is the block behind it ({@link #labelled}). The filter is in {@link StorageLabelBlockEntity}; the overflow mark is in the state,
 * so the client draws it (a brass rim) and assembly, docking and a blueprint carry it with nothing more to do. It stays where it is when its
 * container goes, as nothing may pop off into space. What it says steers where a Fabricator's storage puts things ({@link StoragePut}).
 */
public class StorageLabelBlock extends Block implements IBE<StorageLabelBlockEntity>, IWrenchable, SimpleWaterloggedBlock {
    public static final MapCodec<StorageLabelBlock> CODEC = simpleCodec(StorageLabelBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty OVERFLOW = BooleanProperty.create("overflow");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** How far the plate stands off its container, in sixteenths of a block. */
    static final int THICK = 2;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.UP, Block.box(1, 0, 1, 15, THICK, 15),
            Direction.DOWN, Block.box(1, 16 - THICK, 1, 15, 16, 15),
            Direction.NORTH, Block.box(1, 1, 16 - THICK, 15, 15, 16),
            Direction.SOUTH, Block.box(1, 1, 0, 15, 15, THICK),
            Direction.WEST, Block.box(16 - THICK, 1, 1, 16, 15, 15),
            Direction.EAST, Block.box(0, 1, 1, THICK, 15, 15)));

    public StorageLabelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(OVERFLOW, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<StorageLabelBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OVERFLOW, WATERLOGGED);
    }

    /** The block a label at {@code pos} speaks for: the one its back is on. */
    public static BlockPos labelled(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING).getOpposite());
    }

    /** Marks the label at {@code pos} as an overflow or takes the mark off; its filter stays. False when it already was. */
    public static boolean setOverflow(Level level, BlockPos pos, BlockState state, boolean overflow) {
        return state.getValue(OVERFLOW) != overflow && level.setBlock(pos, state.setValue(OVERFLOW, overflow), Block.UPDATE_ALL);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace())
                .setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return state;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    /**
     * A click on the face beside the slot ({@link StorageLabelSlot}) does what one on it does: Create's own handler has taken those on it, and
     * leaves the same ones alone (a wrench, a clipboard, a sneak, adventure mode).
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        FilteringBehaviour filtering = BlockEntityBehaviour.get(level, pos, FilteringBehaviour.TYPE);
        if (filtering == null || hit.getDirection() != state.getValue(FACING) || filtering.bypassesInput(player.getMainHandItem())
                || AllBlocks.CLIPBOARD.isIn(player.getMainHandItem()) || !ValueSettingsInputHandler.canInteract(player) || !filtering.mayInteract(player)) {
            return super.useItemOn(held, state, level, pos, player, hand, hit);
        }
        filtering.onShortInteract(player, hand, hit.getDirection(), hit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /** A wrench flips the overflow mark, wherever on the plate it is used, and says which it is now; sneaking picks the label up. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide()) {
            boolean overflow = !state.getValue(OVERFLOW);
            if (setOverflow(level, context.getClickedPos(), state, overflow)) {
                IWrenchable.playRotateSound(level, context.getClickedPos());
                if (context.getPlayer() != null) {
                    context.getPlayer().displayClientMessage(Component.translatable("message.void_reclaimer.storage_label.overflow_" + (overflow ? "on" : "off")), true);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Create's removal: the block entity's {@code destroy} drops the filter in the slot. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<StorageLabelBlockEntity> getBlockEntityClass() {
        return StorageLabelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends StorageLabelBlockEntity> getBlockEntityType() {
        return ModBlockEntities.STORAGE_LABEL.get();
    }
}
