package com.voidreclaimer.flight;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A flying body's sneaking use (the owner's answer of 2026-11-24, n1124f-fabricator-sneak-place). In flight Shift is the down thruster:
 * the client's controller takes the key and clears vanilla's sneak, so the server never saw a flying player sneak, and a block in hand
 * used on a Fabricator (or any block with a use of its own) opened it, Shift held or not. Nothing could be set against the one block
 * a new player has. Here a use with a block in hand while the thrust-down key is held skips the block's own use, as a sneaking use
 * does in the plain game, so the block is set against it. Both sides run it: the client's own prediction then agrees with the server.
 * Only a block in hand: any other item keeps the block's use, as a flying player holding Shift to sink past a machine expects.
 *
 * <p>An empty hand is the other half (the owner's answer of 2026-11-26, n1126b-sneak-use-in-flight): a block in
 * {@code #void_reclaimer:sneak_use} (the Launch Controller, the station hearts, the Spire, the Holo Projector, the Docking Clamp) answers
 * a sneaking use with an empty hand, which a flying player could never give. With the thrust-down key held and the main hand empty, the
 * block's own use runs here with the sneak set for that call alone, on both sides. The client lets such a click through before the
 * active tool's own sneaking use ({@code ClientNaniteController.onUseKey}), standing or flying.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class FlightSneakUse {
    private FlightSneakUse() {}

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (setsABlock(player, event.getItemStack())) {
            event.setUseBlock(TriState.FALSE);
        }
        if (emptyHandSneak(player, event.getHand(), event.getItemStack().isEmpty(), event.getLevel().getBlockState(event.getPos()))) {
            boolean was = player.isShiftKeyDown();
            InteractionResult result;
            player.setShiftKeyDown(true);
            try {
                result = event.getLevel().getBlockState(event.getPos()).useWithoutItem(event.getLevel(), player, event.getHitVec());
            } finally {
                player.setShiftKeyDown(was);
            }
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    /**
     * Whether a use with this stack is a flying body's sneaking use that sets a block: a block in hand and the thrust-down key held.
     * An item in {@code #void_reclaimer:sneak_use} (the Helper Drone, whose sneaking use on a block links it) counts as a block does:
     * the block clicked is not used, the item is (n1126e-sneak-key-in-flight).
     * A handler that takes a plain click for itself ({@code machine/HandFeeding}) asks this beside the sneak flag, which a flying
     * body never has.
     */
    public static boolean setsABlock(Player player, ItemStack stack) {
        return (stack.getItem() instanceof BlockItem || stack.is(ModTags.SNEAK_USE_ITEMS)) && player.getData(ModAttachments.FLIGHT_INPUT).down();
    }

    /**
     * Whether a use by {@code player} counts as a sneaking one: the game's own sneak, or a flying body's thrust-down key. For the uses
     * that are not a block's ({@code #void_reclaimer:sneak_use} covers those): the Helper Drone taken back, and its item's links.
     */
    public static boolean sneaking(Player player) {
        return player.isShiftKeyDown() || player.getData(ModAttachments.FLIGHT_INPUT).down();
    }

    /** Whether this click is a flying body's empty-hand sneaking use of a block that is made for one. */
    static boolean emptyHandSneak(Player player, InteractionHand hand, boolean handEmpty, BlockState state) {
        return hand == InteractionHand.MAIN_HAND && handEmpty && !player.isShiftKeyDown() && state.is(ModBlocks.SNEAK_USE)
                && player.getData(ModAttachments.FLIGHT_INPUT).down();
    }
}
