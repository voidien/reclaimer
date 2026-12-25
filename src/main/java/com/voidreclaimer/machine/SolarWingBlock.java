package com.voidreclaimer.machine;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.control.ReadoutClick;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Folded Solar Wing's root: a mount one block big that a wing of solar sheet folds out of, {@link SolarWingRules#LENGTH} blocks away from what
 * it is on, and back into. A right-click or a redstone signal moves it, and every wing beside it that opens the same way with it. Out, the wing's
 * blocks are {@link SolarWingSheetBlock}s, so nothing can be built or flown through them; {@link SolarWingBlockEntity} makes its power.
 */
public class SolarWingBlock extends BaseEntityBlock {
    public static final MapCodec<SolarWingBlock> CODEC = simpleCodec(SolarWingBlock::new);
    /** The way it unfolds: level, as a sheet stood on edge would never face the sky. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** The most wings that move as one. */
    public static final int MOST = 64;
    private static final VoxelShape[] SHAPES = new VoxelShape[4];

    static {
        for (Direction way : Direction.Plane.HORIZONTAL) {
            SHAPES[way.get2DDataValue()] = switch (way) {
                case SOUTH -> box(0, 3, 0, 16, 13, 8);
                case NORTH -> box(0, 3, 8, 16, 13, 16);
                case EAST -> box(0, 3, 0, 8, 13, 16);
                default -> box(8, 3, 0, 16, 13, 16);
            };
        }
    }

    public SolarWingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<SolarWingBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, POWERED);
    }

    /** Away from the side it is put on; on a floor or a ceiling, the way the body looks. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection());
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
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarWingBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.SOLAR_WING.get(), SolarPanelBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SolarWingBlockEntity wing) {
            player.displayClientMessage(wing.move(!state.getValue(OPEN)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide()) {
            return;
        }
        List<BlockPos> row = row(level, pos);
        boolean signal = row.stream().anyMatch(level::hasNeighborSignal);
        if (signal != state.getValue(POWERED)) {
            row.forEach(at -> level.setBlock(at, level.getBlockState(at).setValue(POWERED, signal), Block.UPDATE_CLIENTS));
            if (level.getBlockEntity(pos) instanceof SolarWingBlockEntity wing) {
                wing.move(signal);
            }
        }
    }

    /** The sheets go first, so that aboard a ship none is ever cut loose on its own. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            clearSheets(level, pos, state.getValue(FACING));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** The wings that move as one with the one at {@code pos}, itself first: side by side, opening the same way. */
    public static List<BlockPos> row(Level level, BlockPos pos) {
        List<BlockPos> row = new ArrayList<>(List.of(pos));
        if (!(level.getBlockState(pos).getBlock() instanceof SolarWingBlock)) {
            return row;
        }
        Direction way = level.getBlockState(pos).getValue(FACING);
        for (Direction side : List.of(way.getClockWise(), way.getCounterClockWise())) {
            BlockPos next = pos.relative(side);
            while (row.size() < MOST && level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof SolarWingBlock && level.getBlockState(next).getValue(FACING) == way) {
                row.add(next);
                next = next.relative(side);
            }
        }
        return row;
    }

    /** Takes the sheets of the wing at {@code root} away, the farthest first. */
    static void clearSheets(Level level, BlockPos root, Direction way) {
        for (int out = SolarWingRules.LENGTH; out >= 1; out--) {
            BlockPos at = root.relative(way, out);
            if (level.isLoaded(at) && level.getBlockState(at) == ModBlocks.SOLAR_WING_SHEET.get().sheet(way, out)) {
                level.removeBlock(at, false);
            }
        }
    }
}
