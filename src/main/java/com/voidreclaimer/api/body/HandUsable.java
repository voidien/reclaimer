package com.voidreclaimer.api.body;

import net.minecraft.world.entity.player.Player;

/**
 * An entity a right-click should reach by hand. An empty hand normally fires the active tool module at whatever is in front of it, so an entity
 * with something to do on a right-click implements this, as a block is reached anyway. Asked on the client, so it must not change anything.
 */
public interface HandUsable {
    /** Whether a right-click from {@code player} now is for this entity and not for their tool. */
    boolean usedByHand(Player player);
}
