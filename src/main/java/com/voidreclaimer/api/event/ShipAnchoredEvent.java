package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A Station Anchor has taken hold of its station, on the game bus and the server side: it is assembled, switched to hold and has
 * charge, so from now on the station's speeds are taken away after each physics step and paid for from the Anchor's reserve. It comes when the
 * station is assembled with a charged Anchor, when the Anchor is switched to hold, and each time an empty Anchor has charge again.
 *
 * <p>Once each time it takes hold; {@link ShipLetGoEvent} comes before it can come again. Told only, nothing to change.
 */
public final class ShipAnchoredEvent extends Event {
    private final ServerLevel level;
    private final UUID ship;
    private final BlockPos anchor;

    public ShipAnchoredEvent(ServerLevel level, UUID ship, BlockPos anchor) {
        this.level = level;
        this.ship = ship;
        this.anchor = anchor.immutable();
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The station, by Sable's id for it. */
    public UUID getShip() {
        return ship;
    }

    /** The Anchor's block, in the station's own plot. */
    public BlockPos getAnchor() {
        return anchor;
    }
}
