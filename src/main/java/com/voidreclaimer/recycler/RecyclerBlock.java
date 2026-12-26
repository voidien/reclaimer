package com.voidreclaimer.recycler;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.control.ReadoutClick;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The Recycler: built items back into dust, one at a time, by Forge Energy ({@link RecyclerBlockEntity}). By hand, whatever the main hand holds goes
 * into its slot and an empty bucket is filled from its tank; an empty hand takes back what it refuses, then the dust the body has room for,
 * then what waits in the slot, and otherwise reads it.
 */
public class RecyclerBlock extends BaseEntityBlock {
    public static final MapCodec<RecyclerBlock> CODEC = simpleCodec(RecyclerBlock::new);
    /** Its lights: on while it works and a second after, as the Powered Press's. A look and no more. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public RecyclerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected MapCodec<RecyclerBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RecyclerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.RECYCLER.get(), level.isClientSide() ? RecyclerBlockEntity::clientTick : RecyclerBlockEntity::serverTick);
    }

    /** Broken, what is in its slot drops; its dust and what it could not read go with its item (the loot table reads the block after this). */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof RecyclerBlockEntity recycler) {
            recycler.dropKeptAsItBreaks(level);
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), recycler.inventory().getStackInSlot(0).copy());
            recycler.emptySlots();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        // The off hand puts nothing in: an empty main hand asks for the dust, and the game tries what the other holds after it.
        if (hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(pos) instanceof RecyclerBlockEntity recycler) || stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        ItemStack left = ItemHandlerHelper.insertItem(recycler.items(), stack.copy(), level.isClientSide());
        if (left.getCount() == stack.getCount()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            if (!player.getAbilities().instabuild) {
                stack.setCount(left.getCount());
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2f, 0.8f);
            Component warning = recycler.warning();
            if (warning != null) {
                player.displayClientMessage(warning, true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player) || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RecyclerBlockEntity recycler) {
            // A machine's fake player has no reserve: dust it took would go to a body nobody has.
            boolean hasReserve = player instanceof ServerPlayer && !(player instanceof FakePlayer);
            if (recycler.refuses() && recycler.give(player) || hasReserve && recycler.dustTo((ServerPlayer) player) || recycler.give(player)) {
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2f, 1.2f);
            } else {
                player.displayClientMessage(hasReserve && recycler.dust().total() > 0f
                        ? Component.translatable("message.void_reclaimer.dust_tank.reserve_full") : recycler.statusLine(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
