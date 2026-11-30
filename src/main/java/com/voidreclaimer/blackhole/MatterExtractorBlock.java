package com.voidreclaimer.blackhole;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Matter Extractor (black holes Phase 6 PR 5; the Running page's section "Black holes Phase 6"): the controller of a 3 x 3 x 3
 * casing that stands in front of the player placing it, the extractor in the middle of its near face ({@link ExtractorCasing}).
 * Sneak-use with an empty hand forms the casing, or sets it down; a right-click says whether it is formed and the energy it holds. It
 * runs on Forge Energy from any side. See {@link MatterExtractorBlockEntity}.
 */
public class MatterExtractorBlock extends BaseEntityBlock {
    public static final MapCodec<MatterExtractorBlock> CODEC = simpleCodec(MatterExtractorBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public MatterExtractorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<MatterExtractorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** The casing stands in front of the player placing it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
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
        return new MatterExtractorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.MATTER_EXTRACTOR.get(), MatterExtractorBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MatterExtractorBlockEntity extractor) {
            if (player.isShiftKeyDown()) {
                ExtractorAssembly.toggle(extractor, player);
            } else {
                player.displayClientMessage(line(extractor), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** What a right-click says: formed and the energy it holds, or how to form it. */
    public static Component line(MatterExtractorBlockEntity extractor) {
        return extractor.formed()
                ? Component.translatable("message.void_reclaimer.matter_extractor.reads_formed", extractor.stored(), extractor.capacity())
                : Component.translatable("message.void_reclaimer.matter_extractor.reads_not_formed", extractor.stored(), extractor.capacity());
    }
}
