package com.voidreclaimer.flight;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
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
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class FlightSneakUse {
    private FlightSneakUse() {}

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getItemStack().getItem() instanceof BlockItem && player.getData(ModAttachments.FLIGHT_INPUT).down()) {
            event.setUseBlock(TriState.FALSE);
        }
    }
}
