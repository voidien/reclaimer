package com.voidreclaimer.api.event;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A Docking Clamp has just docked a ship, on the game bus and the server side: the ship's blocks have moved into the station's plot, the
 * two are one body, and the ship it was is gone until the clamp lets it go ({@link ShipUndockedEvent}). The clamp already reads as docked.
 *
 * <p>Once for each docking, by redstone, a hand or a computer alike. Told only, nothing to change: a clamp that turned a ship away (not
 * level, a landing cell taken) fires nothing.
 */
public final class ShipDockedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos clamp;
    private final UUID station;
    private final UUID vessel;
    private final String name;
    private final List<BlockPos> blocks;

    public ShipDockedEvent(ServerLevel level, BlockPos clamp, UUID station, UUID vessel, String name, List<BlockPos> blocks) {
        this.level = level;
        this.clamp = clamp.immutable();
        this.station = station;
        this.vessel = vessel;
        this.name = name;
        this.blocks = List.copyOf(blocks);
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The clamp's block, in the station's plot. */
    public BlockPos getClamp() {
        return clamp;
    }

    /** The station the clamp is built into, by Sable's id for it. */
    public UUID getStation() {
        return station;
    }

    /** The id the docked ship had while it was its own ship. It will get a new one when it is let go. */
    public UUID getVessel() {
        return vessel;
    }

    /** The docked ship's name, or an empty string for a ship that was never named. It keeps the name when it is let go. */
    public String getName() {
        return name;
    }

    /** Where the docked ship's blocks are now, in the station's plot. Cannot be changed. */
    public List<BlockPos> getBlocks() {
        return blocks;
    }
}
