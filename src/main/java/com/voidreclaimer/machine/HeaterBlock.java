package com.voidreclaimer.machine;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The Heater: Create's Basin heat without a Blaze, which needs the locked Nether (the owner's answer of 2026-11-02). It carries Create's
 * own {@link BlazeBurnerBlock#HEAT_LEVEL}, which a Basin above reads, so Create treats it as a Burner. Fuel by hand, funnel or hopper;
 * power through any Forge Energy cable. Right-click reads it, unless a block is in hand: that is set against it. See {@link HeaterBlockEntity}.
 */
public class HeaterBlock extends BaseEntityBlock {
    public static final MapCodec<HeaterBlock> CODEC = simpleCodec(HeaterBlock::new);

    public HeaterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.NONE));
    }

    /** Light by heat: dark when cold, a warm glow heated, bright superheated. */
    public static int light(BlockState state) {
        return switch (state.getValue(BlazeBurnerBlock.HEAT_LEVEL)) {
            case NONE, SMOULDERING -> 0;
            case FADING, KINDLED -> 10;
            case SEETHING -> 15;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlazeBurnerBlock.HEAT_LEVEL);
    }

    @Override
    protected MapCodec<HeaterBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeaterBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.HEATER.get(), HeaterBlockEntity::serverTick);
    }

    /** A broken Heater drops the fuel waiting in it. The piece already burning is spent, and its power goes with the block. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof HeaterBlockEntity heater) {
            // What it kept as saved and can read now drops with its fuel; what it can't read goes with its item (the loot table, L134).
            heater.dropKept(level);
            ItemStack waiting = heater.fuel().extractItem(0, Integer.MAX_VALUE, false);
            if (!waiting.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, waiting));
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Fuel goes in by hand; anything else falls through to the readout. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof HeaterBlockEntity heater) || !HeaterBlockEntity.isFuel(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            ItemStack left = heater.fuel().insertItem(0, stack.copy(), false);
            int taken = stack.getCount() - left.getCount();
            if (taken > 0 && !player.getAbilities().instabuild) {
                stack.shrink(taken);
            }
            player.displayClientMessage(heater.readout(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /**
     * An empty hand, or anything that is not a block, reads the Heater. A block in hand is set against it as against any plain block
     * (the owner's answer of 2026-11-25, n1124f-heater-place-against): Shift is the down thruster in flight, so a player has no
     * sneaking use to fall back on, and a fan's Depot or a Basin's frame could not be built on a Heater.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.getMainHandItem().getItem() instanceof BlockItem) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HeaterBlockEntity heater) {
            if (HeaterRules.givesFuelBack(player.getMainHandItem().isEmpty(), heater.fuel().getStackInSlot(0).getCount())) {
                ItemStack back = heater.fuel().extractItem(0, Integer.MAX_VALUE, false);
                int given = back.getCount();
                ItemHandlerHelper.giveItemToPlayer(player, back);
                player.displayClientMessage(Component.translatable("message.void_reclaimer.heater.took_back", given, heater.burningTicks() / 20)
                        .withStyle(ChatFormatting.GRAY), true);
            } else {
                player.displayClientMessage(heater.readout(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
