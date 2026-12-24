package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A Docking Clamp or a Hangar Cradle ("the clamp" here, either) has just let its ship go, on the game bus and the server side: the blocks it held are their own ship again, with the name
 * and the data the ship docked with ({@link ShipDockedEvent}), moving as the station moves. The clamp, if it still stands, already holds
 * nothing.
 *
 * <p>Once for each ship let go: by redstone, a hand or a computer, or a tick after the clamp was broken or blown off, when there is no
 * clamp at {@link #getClamp} any more. Told only, nothing to change. A clamp whose ship had no block left, or could not be made a ship
 * again, fires nothing.
 */
public final class ShipUndockedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos clamp;
    @Nullable
    private final UUID station;
    private final UUID vessel;
    private final String name;

    public ShipUndockedEvent(ServerLevel level, BlockPos clamp, @Nullable UUID station, UUID vessel, String name) {
        this.level = level;
        this.clamp = clamp.immutable();
        this.station = station;
        this.vessel = vessel;
        this.name = name;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the clamp is, or was if it has just been broken, in the station's plot. */
    public BlockPos getClamp() {
        return clamp;
    }

    /** The station the clamp is built into, by Sable's id for it; null if there is no ship at the clamp's place any more. */
    @Nullable
    public UUID getStation() {
        return station;
    }

    /** The ship let go, by Sable's id for it: a new id, not the one it docked with. */
    public UUID getVessel() {
        return vessel;
    }

    /** The ship's name, or an empty string for a ship that was never named. */
    public String getName() {
        return name;
    }
}
