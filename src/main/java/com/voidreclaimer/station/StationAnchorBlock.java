package com.voidreclaimer.station;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Station Anchor block: sneak-right-click assembles the blocks connected to it into a small station (a Sable ship) or
 * sets the station down again, as at a Station Core; right-click says what it is and how big a station it takes. Its item's
 * custom name becomes the station's name.
 */
public class StationAnchorBlock extends BaseEntityBlock {
    public static final MapCodec<StationAnchorBlock> CODEC = simpleCodec(StationAnchorBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public StationAnchorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<StationAnchorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StationAnchorBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof StationAnchorBlockEntity anchor) {
            anchor.setOwner(player.getUUID());
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof StationAnchorBlockEntity anchor)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer server) {
                StationAssembly.use(anchor, server);
            }
        } else {
            // The screen says the rest: the reserve, the switch, and how to assemble.
            player.openMenu(anchor);
        }
        return InteractionResult.CONSUME;
    }

    /** An Anchor that holds its station lets go as its block goes. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server
                && level.getBlockEntity(pos) instanceof StationAnchorBlockEntity anchor) {
            anchor.letGoRemoved(server);
            // Sable moves a block by copying it and clearing the old place as a piston would: the copy keeps the owner's line and takes
            // it along (StationAnchorBlockEntity.followLine). Only an Anchor that is gone takes it back.
            if (!movedByPiston) {
                anchor.forgetMissed(server);
            }
            // What it kept as saved and can read now drops with its chest; what it can't read goes with its item (the loot table, L134).
            anchor.dropKept(level);
            for (int slot = 0; slot < anchor.chest().getSlots(); slot++) {
                net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), anchor.chest().getStackInSlot(slot));
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Tells the client what the goggles say, uses the upkeep, and tells addons when it takes hold and lets go. */
    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state,
            net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, com.voidreclaimer.registry.ModBlockEntities.STATION_ANCHOR.get(), StationAnchorBlockEntity::serverTick);
    }

    /** How to assemble the station or set it down, as the Anchor's screen says it: its name and the most blocks it takes. */
    public static Component status(boolean assembled, Component name, int maxBlocks) {
        return status(assembled ? com.voidreclaimer.station.AnchorRules.HOLDING : com.voidreclaimer.station.AnchorRules.NOT_A_STATION, name, maxBlocks);
    }

    /** The same for the state {@link AnchorRules#state} gives: an Anchor built into a vessel that is not its station says so, and how to make one. */
    public static Component status(int state, Component name, int maxBlocks) {
        return Component.translatable(AnchorRules.statusKey(state), name, maxBlocks, Component.keybind("key.sneak"), Component.keybind("key.use"));
    }
}
