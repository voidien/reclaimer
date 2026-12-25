package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * An Airlock Panel: put up inside a closed room with two of our doors or more, it lets only one of them stand open. A hand, or a redstone signal
 * as it comes on, asks for the next one ({@link AirlockCycle}).
 */
public class AirlockPanelBlock extends FacePieceBlock implements EntityBlock {
    public static final MapCodec<AirlockPanelBlock> PANEL_CODEC = simpleCodec(AirlockPanelBlock::new);
    public static final EnumProperty<AirlockCycle.Look> LOOK = EnumProperty.create("look", AirlockCycle.Look.class);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public AirlockPanelBlock(Properties properties) {
        super(3, properties);
        registerDefaultState(defaultBlockState().setValue(LOOK, AirlockCycle.Look.OFF).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends AirlockPanelBlock> codec() {
        return PANEL_CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LOOK, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AirlockPanelBlockEntity panel) {
            Component refusal = panel.press();
            if (refusal != null) {
                player.displayClientMessage(refusal, true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        boolean signal = level.hasNeighborSignal(pos);
        if (level.isClientSide() || signal == state.getValue(POWERED)) {
            return;
        }
        level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
        if (signal && level.getBlockEntity(pos) instanceof AirlockPanelBlockEntity panel) {
            panel.press();
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirlockPanelBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != ModBlockEntities.AIRLOCK_PANEL.get() ? null : (at, pos, now, entity) -> ((AirlockPanelBlockEntity) entity).tick();
    }
}
