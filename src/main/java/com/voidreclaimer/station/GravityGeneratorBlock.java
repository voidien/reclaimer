package com.voidreclaimer.station;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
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

/**
 * A Gravity Generator: while it has Forge Energy, a sphere around it has gravity again. It goes on any face, and {@link #FACING} points
 * away from what it is fixed to, which is the floor of a plane field. Right-click reads it, a sneak-click steps its radius, Create's wrench
 * swaps its mode and a sneaking wrench its shape (sphere or box), a redstone signal switches it off, and a computer sets them all. See {@link GravityGeneratorBlockEntity}.
 */
public class GravityGeneratorBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<GravityGeneratorBlock> CODEC = simpleCodec(GravityGeneratorBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public GravityGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(LIT, false).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<GravityGeneratorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace())
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        boolean signal = level.hasNeighborSignal(pos);
        if (!level.isClientSide() && signal != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
        }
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
        return new GravityGeneratorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.GRAVITY_GENERATOR.get(), GravityGeneratorBlockEntity::serverTick);
    }

    /** Right-click reads it; a sneak-click with an empty hand steps its radius first. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof GravityGeneratorBlockEntity generator) {
            if (player.isSecondaryUseActive()) {
                generator.stepRadius();
            }
            player.displayClientMessage(generator.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Create's wrench swaps the mode, point or plane, rather than turning the block: which face it stands on is where it was placed. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide() && level.getBlockEntity(context.getClickedPos()) instanceof GravityGeneratorBlockEntity generator) {
            generator.setMode(generator.mode().other());
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(generator.readout(), true);
            }
            IWrenchable.playRotateSound(level, context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * A sneaking wrench swaps the shape, sphere or box (Track G2), instead of picking the block up as Create's wrench does elsewhere:
     * the owner's plan puts the shape there. The box is a plane field's; a point field stays a sphere and says so in its readout.
     */
    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide() && level.getBlockEntity(context.getClickedPos()) instanceof GravityGeneratorBlockEntity generator) {
            generator.setBoxShape(!generator.boxShape());
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(generator.readout(), true);
            }
            IWrenchable.playRotateSound(level, context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
