package com.voidreclaimer.blackhole;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.Locale;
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

    /**
     * Broken: its output's items and what waits drop, what it kept as saved and can now read drops too, and its dust spills; what it kept
     * and can't read goes with its item (the loot table, L134). Copied into a ship by Sable, it was cleared first.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server
                && level.getBlockEntity(pos) instanceof MatterExtractorBlockEntity extractor) {
            extractor.dropKept(level);
            for (int slot = 0; slot < extractor.inventory().getSlots(); slot++) {
                net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        extractor.inventory().getStackInSlot(slot).copy());
            }
            extractor.spill(server);
            extractor.emptied();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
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
                // Its screen (step 9b): the output to take from, under the goggles' lines of what it reads.
                player.openMenu(extractor);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /**
     * What a right-click said before its screen (step 9b), read now by its tests: how to form it; formed, the energy it holds and what its last pass read, the share of full output it
     * earns and where, or what stops it.
     */
    public static Component line(MatterExtractorBlockEntity extractor) {
        if (!extractor.formed()) {
            return Component.translatable("message.void_reclaimer.matter_extractor.reads_not_formed", extractor.stored(), extractor.capacity());
        }
        ExtractorReading reading = extractor.reading();
        if (reading.why() == ExtractorReading.Why.NOT_FORMED) {
            return Component.translatable("message.void_reclaimer.matter_extractor.reads_formed", extractor.stored(), extractor.capacity());
        }
        if (reading.working()) {
            return Component.translatable("message.void_reclaimer.matter_extractor.reads_working", oneDecimal(reading.share() * 100.0),
                    Component.translatable("message.void_reclaimer.matter_extractor.standing." + reading.standing().name().toLowerCase(Locale.ROOT)),
                    oneDecimal(reading.depth()), reading.sharing(), extractor.stored(), extractor.capacity());
        }
        return Component.translatable("message.void_reclaimer.matter_extractor.reads_stopped", extractor.stored(), extractor.capacity(), why(reading));
    }

    /**
     * Its goggle and Jade line: extracting with its share, where it stands and how many share its black hole; or what stops it; or, formed
     * and not yet read, that its first pass is coming.
     */
    public static net.minecraft.network.chat.MutableComponent status(MatterExtractorBlockEntity extractor) {
        if (!extractor.formed()) {
            return Component.translatable("goggles.void_reclaimer.matter_extractor.stopped", why(ExtractorReading.stopped(ExtractorReading.Why.NOT_FORMED)));
        }
        ExtractorReading reading = extractor.reading();
        if (reading.why() == ExtractorReading.Why.NOT_FORMED) {
            return Component.translatable("goggles.void_reclaimer.matter_extractor.unread");
        }
        if (reading.working()) {
            return Component.translatable("goggles.void_reclaimer.matter_extractor.working", oneDecimal(reading.share() * 100.0),
                    Component.translatable("message.void_reclaimer.matter_extractor.standing." + reading.standing().name().toLowerCase(Locale.ROOT)),
                    reading.sharing());
        }
        return Component.translatable("goggles.void_reclaimer.matter_extractor.stopped", why(reading));
    }

    /** What stops it, in words. */
    public static Component why(ExtractorReading reading) {
        String key = "message.void_reclaimer.matter_extractor.why." + reading.why().name().toLowerCase(Locale.ROOT);
        return switch (reading.why()) {
            case OUT_OF_BAND -> Component.translatable(key, oneDecimal(reading.depth()), oneDecimal(reading.workingBand()));
            case UNPOWERED -> Component.translatable(key, Config.BLACK_HOLE_EXTRACTOR_ENERGY.get());
            default -> Component.translatable(key);
        };
    }

    private static String oneDecimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
