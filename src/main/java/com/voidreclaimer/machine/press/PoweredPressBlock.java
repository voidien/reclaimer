package com.voidreclaimer.machine.press;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.control.ReadoutClick;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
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
 * The Powered Press: four things at once under one ram, driven by Forge Energy and a little dust ({@link PoweredPressBlockEntity}). By hand, a
 * thing it can press goes on its pads and a Dust Bucket into its tank; an empty hand takes what it made, then gives it dust from the body when it
 * has none or nothing lies on it, then takes what lies on its pads, and otherwise reads it.
 */
public class PoweredPressBlock extends BaseEntityBlock {
    public static final MapCodec<PoweredPressBlock> CODEC = simpleCodec(PoweredPressBlock::new);
    /** Its lights: on while it works ({@link PressMotion#lit}). A look and no more. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public PoweredPressBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected MapCodec<PoweredPressBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PoweredPressBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.POWERED_PRESS.get(), level.isClientSide() ? PoweredPressBlockEntity::clientTick : PoweredPressBlockEntity::serverTick);
    }

    /** Broken, what it holds drops; its dust and what it could not read go with its item (the loot table reads the block after this). */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof PoweredPressBlockEntity press) {
            press.dropKeptAsItBreaks(level);
            for (int slot = 0; slot < press.inventory().getSlots(); slot++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), press.inventory().getStackInSlot(slot).copy());
            }
            press.emptySlots();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PoweredPressBlockEntity press) || stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        ItemStack left = ItemHandlerHelper.insertItem(press.items(), stack.copy(), level.isClientSide());
        if (left.getCount() == stack.getCount()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            if (!player.getAbilities().instabuild) {
                stack.setCount(left.getCount());
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2f, 0.8f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player) || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PoweredPressBlockEntity press) {
            // A machine's fake player has no dust to give.
            boolean gives = player instanceof ServerPlayer && !(player instanceof FakePlayer);
            if (press.give(player, PressRules.PADS, PressRules.PADS + PressRules.OUTPUTS)
                    || gives && press.wantsDust() && press.dustFrom((ServerPlayer) player)
                    || press.give(player, 0, PressRules.PADS)) {
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2f, 1.2f);
            } else {
                player.displayClientMessage(press.statusLine(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
