package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A Station Anchor that held its station ({@link ShipAnchoredEvent}) has let it go, on the game bus and the server side: its reserve
 * ran out ({@link #isEmpty}), it was switched to drift, the station was set down or the Anchor broken, or the station was removed whole
 * (a black hole's edge took it: told once that tick is over, the station gone). The station keeps whatever speed it has and drifts like
 * any ship. An empty Anchor takes hold again on its own once it has charge. A station that only unloads is not let go: its Anchors unload
 * with it and hold it again as it loads, telling nothing.
 *
 * <p>Once each time it lets go. Told only, nothing to change.
 */
public final class ShipLetGoEvent extends Event {
    private final ServerLevel level;
    private final UUID ship;
    private final BlockPos anchor;
    private final boolean empty;

    public ShipLetGoEvent(ServerLevel level, UUID ship, BlockPos anchor, boolean empty) {
        this.level = level;
        this.ship = ship;
        this.anchor = anchor.immutable();
        this.empty = empty;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The station it held, by Sable's id for it; the station may be gone (set down, broken up or removed whole). */
    public UUID getShip() {
        return ship;
    }

    /** The Anchor's block, in the station's plot: where it was, when the station was set down or the Anchor broken. */
    public BlockPos getAnchor() {
        return anchor;
    }

    /** Whether the reserve ran out; false when it was switched to drift, set down, broken or removed whole. */
    public boolean isEmpty() {
        return empty;
    }
}
