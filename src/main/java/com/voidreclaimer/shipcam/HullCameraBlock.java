package com.voidreclaimer.shipcam;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.control.ReadoutClick;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Hull Camera (ship cameras, {@code docs/design/ships-and-stations.md}, "Ship cameras: the system"): a small block on any face,
 * looking out from it, as a button sits; {@link #FACING} is the way it looks. It needs no power. Its id, range and name are its block
 * entity's ({@link HullCameraBlockEntity}); right-click reads them.
 */
public class HullCameraBlock extends BaseEntityBlock {
    public static final MapCodec<HullCameraBlock> CODEC = simpleCodec(HullCameraBlock::new);
    /** The way it looks: away from the face it was placed on. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.UP, Block.box(5, 0, 5, 11, 6, 11),
            Direction.DOWN, Block.box(5, 10, 5, 11, 16, 11),
            Direction.NORTH, Block.box(5, 5, 10, 11, 11, 16),
            Direction.SOUTH, Block.box(5, 5, 0, 11, 11, 6),
            Direction.WEST, Block.box(10, 5, 5, 16, 11, 11),
            Direction.EAST, Block.box(0, 5, 5, 6, 11, 11)));

    public HullCameraBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<? extends HullCameraBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    /**
     * A camera placed from an item gets a new id at once, so its goggles and readout show it before anything asks, and an item carrying
     * another camera's saved data does not make a second camera with its id.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HullCameraBlockEntity camera) {
            camera.giveNewId();
        }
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
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HullCameraBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HullCameraBlockEntity camera) {
            player.displayClientMessage(camera.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
