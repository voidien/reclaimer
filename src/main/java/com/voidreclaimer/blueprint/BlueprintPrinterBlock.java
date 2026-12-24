package com.voidreclaimer.blueprint;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.control.ReadoutClick;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Blueprint Printer: prints the deployed schematic it holds from the storage beside it, on Forge Energy (see {@link BlueprintPrinterBlockEntity}).
 * It has no screen (a default taken alone, Running page row n1115b-printer-controls): a deployed schematic used on it goes in, swapping out
 * the one there; sneaking with an empty hand takes it out; an empty hand reads it.
 */
public class BlueprintPrinterBlock extends BaseEntityBlock {
    public static final MapCodec<BlueprintPrinterBlock> CODEC = simpleCodec(BlueprintPrinterBlock::new);

    public BlueprintPrinterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<BlueprintPrinterBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlueprintPrinterBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.BLUEPRINT_PRINTER.get(), BlueprintPrinterBlockEntity::serverTick);
    }

    /** A deployed schematic goes in, and the one it held comes back to the hand. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!SchematicPrint.isDeployed(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BlueprintPrinterBlockEntity printer) {
            ItemStack back = printer.insert(stack);
            if (back == null) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint_printer.keeps_unread").withStyle(ChatFormatting.RED), true);
                return ItemInteractionResult.CONSUME;
            }
            stack.shrink(1);
            if (!back.isEmpty()) {
                if (stack.isEmpty()) {
                    player.setItemInHand(hand, back);
                } else if (!player.getInventory().add(back)) {
                    player.drop(back, false);
                }
            }
            player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint_printer.inserted").withStyle(ChatFormatting.AQUA), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Sneaking takes the schematic out; otherwise it says what it is doing. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BlueprintPrinterBlockEntity printer) {
            if (player.isSecondaryUseActive() && player.getMainHandItem().isEmpty() && !printer.schematic().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, printer.take());
            } else {
                player.displayClientMessage(printer.readout(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock()) && level.getBlockEntity(pos) instanceof BlueprintPrinterBlockEntity printer) {
            for (ItemStack stack : printer.drops()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
        super.onRemove(state, level, pos, replacement, moved);
    }
}
