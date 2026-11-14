package com.voidreclaimer.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * A player's main body is gone for good, on the game bus and the server side: what killed it is in {@code #void_reclaimer:leaves_no_wreck}
 * (a black hole's edge), so it left no wreck, no death marker and nothing it carried. The player already wears a new starter body, and that
 * is saved. With the game rule that keeps inventories the body is kept, and this is not fired. A body that leaves a wreck fires
 * {@link MainBodyWreckedEvent} instead.
 */
public final class MainBodyGoneEvent extends Event {
    private final ServerPlayer player;

    public MainBodyGoneEvent(ServerPlayer player) {
        this.player = player;
    }

    public ServerPlayer getPlayer() {
        return player;
    }
}
