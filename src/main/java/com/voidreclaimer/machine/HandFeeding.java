package com.voidreclaimer.machine;

import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Feeding another mod's machine by hand. In deep space nothing falls, so an item thrown at Create's Basin floats beside it, and Q
 * rolls a flying body rather than dropping anything. A right-click with an item on a block of {@code #void_reclaimer:fed_by_click}
 * puts the held stack into that block's item handler instead (the owner's answer of 2026-11-23, n1122a-drop-while-flying). Create's
 * Basin and its belt are in the tag (the belt by the owner's answer of the same day, n1123d-belt-hand-feed: a belt took no item from a
 * click, so a line could only start from a container with a funnel); a pack adds its own.
 *
 * <p>What the block already does with a click stays its own: a sneaking click, a fluid container (a bucket fills or empties a Basin),
 * an item Create can empty or fill (a bottle), and anything in {@code #void_reclaimer:kept_in_hand} (a wrench, the sponge that
 * empties a Basin) all go on to the block as before. So does an item in the block's own list, {@link ModTags#keptInHandAt}: a belt
 * keeps its shaft, its casings, its dyes and the Mechanical Belt item that joins or shortens it.
 *
 * <p>A fluid container on a block of {@code #void_reclaimer:filled_by_click} pours into its tank or fills from it: Create's Spout,
 * which takes no bucket of its own, so Liquid Silicon had to be piped to it (n1122b-spout-bucket).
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
        if (stack.isEmpty() || player.isSpectator() || player.isSecondaryUseActive()) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(ModTags.FILLED_BY_CLICK) && stack.getCapability(Capabilities.FluidHandler.ITEM) != null) {
            pour(event);
            return;
        }
        if (!state.is(ModTags.FED_BY_CLICK) || staysInHand(level, stack) || stack.is(ModTags.keptInHandAt(state.getBlock()))) {
            return;
        }
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, event.getFace());
        if (items == null && event.getFace() != Direction.UP) {
            // Create's belt gives its handler to its top and its open sides only: a click on its end or underside feeds it through the top.
            items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        }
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

    /**
     * A fluid container on a block of {@code #void_reclaimer:filled_by_click}: a full one empties into the block's tank, an empty one
     * fills from it (the owner's answer of 2026-11-23, n1122b-spout-bucket). The click ends here whether or not anything moved, so a
     * bucket the tank has no room for is never emptied into the world beside the machine.
     */
    private static void pour(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        boolean moved = true;
        if (!level.isClientSide) {
            // Create's Spout gives its tank to every face but the one it pours from: a click from below reaches it through the top.
            Direction face = event.getFace() != null && level.getCapability(Capabilities.FluidHandler.BLOCK, pos, event.getFace()) != null
                    ? event.getFace() : Direction.UP;
            moved = FluidUtil.interactWithFluidHandler(event.getEntity(), event.getHand(), level, pos, face);
        }
        event.setCanceled(true);
        event.setCancellationResult(moved ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.FAIL);
    }

    /** An item the block has a use of its own for: a tool named in the tag, a fluid container, or one Create empties or fills. */
    static boolean staysInHand(Level level, ItemStack stack) {
        return stack.is(ModTags.KEPT_IN_HAND) || stack.getCapability(Capabilities.FluidHandler.ITEM) != null
                || GenericItemEmptying.canItemBeEmptied(level, stack) || GenericItemFilling.canItemBeFilled(level, stack);
    }
}
