package com.voidreclaimer.api.event;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A Docking Clamp or a Hangar Cradle ("the clamp" here, either) has just docked a ship, on the game bus and the server side: the ship's blocks have moved into the station's plot, the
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
    private final Map<BlockPos, BlockPos> landings;
    private final boolean hangar;

    /** A docking that does not say where each block came from: {@link #getLanding} answers null for every block. */
    public ShipDockedEvent(ServerLevel level, BlockPos clamp, UUID station, UUID vessel, String name, List<BlockPos> blocks) {
        this(level, clamp, station, vessel, name, List.of(), blocks);
    }

    /**
     * {@code from} is where the ship's blocks were in its own plot, in the order of {@code blocks}, where each is now; an empty
     * {@code from} says nothing of it. Any other length than {@code blocks}' is refused.
     */
    public ShipDockedEvent(ServerLevel level, BlockPos clamp, UUID station, UUID vessel, String name, List<BlockPos> from, List<BlockPos> blocks) {
        this(level, clamp, station, vessel, name, from, blocks, false);
    }

    /** As the one above; {@code hangar} is what {@link #isHangar} answers. */
    public ShipDockedEvent(ServerLevel level, BlockPos clamp, UUID station, UUID vessel, String name, List<BlockPos> from, List<BlockPos> blocks, boolean hangar) {
        if (!from.isEmpty() && from.size() != blocks.size()) {
            throw new IllegalArgumentException("a docking's blocks came from " + from.size() + " places and landed in " + blocks.size());
        }
        Map<BlockPos, BlockPos> landed = new HashMap<>();
        for (int i = 0; i < from.size(); i++) {
            landed.put(from.get(i).immutable(), blocks.get(i).immutable());
        }
        this.landings = Map.copyOf(landed);
        this.level = level;
        this.clamp = clamp.immutable();
        this.station = station;
        this.vessel = vessel;
        this.name = name;
        this.blocks = List.copyOf(blocks);
        this.hangar = hangar;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The clamp's block, in the station's plot. */
    public BlockPos getClamp() {
        return clamp;
    }

    /** Whether a hangar pad parked it, {@link #getClamp} being one of its cradles, and not a Docking Clamp. */
    public boolean isHangar() {
        return hangar;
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

    /**
     * Where the block that was at {@code inVessel}, in the ship's own plot before the dock, is now, in the station's plot: how a
     * listener that knew a block of the ship (its Helm, a chest) finds it again. Null for a place that held no block of the ship,
     * and for every place when the docking did not say (the constructor without {@code from}).
     */
    @Nullable
    public BlockPos getLanding(BlockPos inVessel) {
        return landings.get(inVessel);
    }
}
