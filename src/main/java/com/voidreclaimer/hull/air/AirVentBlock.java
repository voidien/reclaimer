package com.voidreclaimer.hull.air;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.hull.OnFace;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An Air Vent: a grille over a whole face, inside a closed room, that lets gas between the room and the pipe or tank behind it
 * ({@link AirVentBlockEntity}). It closes the face it is on, so a pipe through the wall leaves no hole. Create's wrench sets what it does.
 */
public class AirVentBlock extends Block implements IWrenchable, EntityBlock {
    public static final MapCodec<AirVentBlock> CODEC = simpleCodec(AirVentBlock::new);
    /** Into the room, away from the pipe. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<AirVentMode> MODE = EnumProperty.create("mode", AirVentMode.class);
    /** How far it stands off its face, in sixteenths. */
    private static final int HEIGHT = 3;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            SHAPES.put(facing, Shapes.create(OnFace.turned(facing, new AABB(0, 0, 0, 1, HEIGHT / 16.0, 1))));
        }
    }

    public AirVentBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(MODE, AirVentMode.FILL));
    }

    @Override
    protected MapCodec<AirVentBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Create's wrench sets the next thing it does, whichever side it is held to, and says it: the vent stays on its face. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide()) {
            AirVentMode next = state.getValue(MODE).next();
            level.setBlock(context.getClickedPos(), state.setValue(MODE, next), Block.UPDATE_ALL);
            IWrenchable.playRotateSound(level, context.getClickedPos());
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(next.title(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Broken, it hands what it holds of the room's air to the nearest vent left. A vessel that lifts it has emptied it first, and copied what it held. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!state.is(now.getBlock()) && !moving && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof AirVentBlockEntity vent) {
            vent.handOver(server, state);
        }
        super.onRemove(state, level, pos, now, moving);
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirVentBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != ModBlockEntities.AIR_VENT.get() ? null : (at, pos, now, entity) -> ((AirVentBlockEntity) entity).tick((ServerLevel) at);
    }
}
