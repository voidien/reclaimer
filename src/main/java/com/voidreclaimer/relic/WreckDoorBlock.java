package com.voidreclaimer.relic;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.hull.HullDoors;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The door of a wreck's {@link LockedRoom}: a block of plate, one over the other for a doorway, that opens once and stays open. From
 * outside (the side it {@link #FACING faces}) only waking the wreck opens it ({@link WreckWake}); from inside a hand does, so the room
 * can hold nobody in. Redstone does nothing to it.
 */
public class WreckDoorBlock extends BaseEntityBlock {
    public static final MapCodec<WreckDoorBlock> CODEC = simpleCodec(WreckDoorBlock::new);
    /** The way out of the room it closes. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** What a hand at it from outside is told. */
    public static final String SEALED = "message.void_reclaimer.wreck_door_sealed";
    private static final int JAMB = 2;
    /** Open, its two halves are in the walls but for their edges, across a door that faces north or south, and one that faces east or west. */
    private static final VoxelShape OPEN_NORTH_SOUTH = Shapes.or(Block.box(0, 0, 5, JAMB, 16, 11), Block.box(16 - JAMB, 0, 5, 16, 16, 11));
    private static final VoxelShape OPEN_EAST_WEST = Shapes.or(Block.box(5, 0, 0, 11, 16, JAMB), Block.box(5, 0, 16 - JAMB, 11, 16, 16));

    public WreckDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WreckDoorBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Set down by hand it faces the player, who stands outside. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(OPEN)) {
            return Shapes.block();
        }
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? OPEN_NORTH_SOUTH : OPEN_EAST_WEST;
    }

    /** Open, nothing of it is in a body's way. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(OPEN)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (opensByHand(state, hit.getDirection())) {
                open(level, pos, true);
            } else {
                player.displayClientMessage(Component.translatable(SEALED), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /**
     * Whether a hand on {@code face} of the shut door opens it: on any but the one it turns outward. The face is the block's own, so it holds
     * aboard a vessel too, where the door lies in the vessel's plot, far from the player's eyes. An edge of it can be touched only where the
     * wall beside it is gone, and counts as inside: a door that is in doubt opens, so it holds nobody in.
     */
    public static boolean opensByHand(BlockState state, Direction face) {
        return face != state.getValue(FACING);
    }

    public static boolean isOpen(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof WreckDoorBlock && state.getValue(OPEN);
    }

    /**
     * Opens the closed door at {@code pos}, with the door blocks over and under it that face the same way. No block beside it is told, so
     * opening one at a chunk's edge loads no chunk.
     *
     * @return whether it was there and closed
     */
    static boolean open(Level level, BlockPos pos, boolean sound) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof WreckDoorBlock) || state.getValue(OPEN)) {
            return false;
        }
        level.setBlock(pos, state.setValue(OPEN, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        List<BlockPos> opened = new ArrayList<>(List.of(pos.immutable()));
        for (Direction way : new Direction[] {Direction.UP, Direction.DOWN}) {
            for (BlockPos next = pos.relative(way); level.getBlockState(next).equals(state); next = next.relative(way)) {
                level.setBlock(next, state.setValue(OPEN, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                opened.add(next);
            }
        }
        if (sound) {
            level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 0.7f);
        }
        HullDoors.tellMoved(level, opened, 0f, 1f);
        return true;
    }
}
