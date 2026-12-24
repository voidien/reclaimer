package com.voidreclaimer.control;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;

/**
 * The click on a block whose only use is to print its readout (build-against-readouts). A block in hand goes in against it as against plain
 * plating, or a hull with wires and lamps in it could not be built on: sneaking gets round a block's use, but in flight Shift is the down thruster.
 */
public final class ReadoutClick {
    private ReadoutClick() {}

    /** Whether the readout waits and the click passes: with a block in the main hand, or in the off hand while the main hand is empty. */
    public static boolean standsAside(Player player) {
        return player.getMainHandItem().getItem() instanceof BlockItem
                || player.getMainHandItem().isEmpty() && player.getItemInHand(InteractionHand.OFF_HAND).getItem() instanceof BlockItem;
    }
}
