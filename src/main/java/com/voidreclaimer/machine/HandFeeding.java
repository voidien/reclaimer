package com.voidreclaimer.machine;

import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Feeding another mod's machine by hand. In deep space nothing falls, so an item thrown at Create's Basin floats beside it, and Q
 * rolls a flying body rather than dropping anything. A right-click with an item on a block of {@code #void_reclaimer:fed_by_click}
 * puts the held stack into that block's item handler instead (the owner's answer of 2026-11-23, n1122a-drop-while-flying). Create's
 * Basin is in the tag; a pack adds its own.
 *
 * <p>What the block already does with a click stays its own: a sneaking click, a fluid container (a bucket fills or empties a Basin),
 * an item Create can empty or fill (a bottle), and anything in {@code #void_reclaimer:kept_in_hand} (a wrench, the sponge that
 * empties a Basin) all go on to the block as before.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HandFeeding {
    private HandFeeding() {}

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        BlockPos pos = event.getPos();
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || player.isSpectator() || player.isSecondaryUseActive() || !level.getBlockState(pos).is(ModTags.FED_BY_CLICK)
                || staysInHand(level, stack)) {
            return;
        }
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, event.getFace());
        if (items == null || ItemHandlerHelper.insertItem(items, stack, true).getCount() == stack.getCount()) {
            return;
        }
        if (!level.isClientSide) {
            ItemStack left = ItemHandlerHelper.insertItem(items, stack.copy(), false);
            if (!player.getAbilities().instabuild) {
                stack.setCount(left.getCount());
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2f, 0.8f);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    /** An item the block has a use of its own for: a tool named in the tag, a fluid container, or one Create empties or fills. */
    static boolean staysInHand(Level level, ItemStack stack) {
        return stack.is(ModTags.KEPT_IN_HAND) || stack.getCapability(Capabilities.FluidHandler.ITEM) != null
                || GenericItemEmptying.canItemBeEmptied(level, stack) || GenericItemFilling.canItemBeFilled(level, stack);
    }
}
