package com.voidreclaimer.station;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/**
 * Which of a station's helper drones a Station Core keeps loaded (pure). The owner's answer of 2026-12-21 (row {@code n1221b-away-loading}):
 * a core keeps loaded its own chunk, its tank drones' collect points, and a ferry flying between two Cored stations, within a config cap;
 * and its miners' mine points too (row {@code n1221h-station-drones-which}, the owner's answer of 2026-12-21).
 *
 * <p>A drone that flies into a chunk that is not loaded stops there, so each counted drone's own chunk is kept too, and moved as it flies
 * ({@link StationChunks}): a tank drone costs two chunks (its collect point and where it is), a miner two (its mine point and where it is),
 * a ferry one (where it is). Which drones are the station's (row {@code n1221h-station-drones-which}): a drone whose destination is a block
 * aboard the core's ship, or, for a core in the world, a world block in the core's own chunk; a tank drone is one with a collect point, a
 * miner one with a mine point, a ferry one with a source and no collect or mine point whose source is at a station with a Station Core,
 * this one or another. Those the last look kept come first, then the nearest, while the cap
 * allows: the core's chunk and each kept drone's chunks are counted apart, so the station never keeps more than {@code cap} chunks, even
 * when drones that shared a chunk part.
 */
public final class KeptDrones {
    private KeptDrones() {}

    /** The chunks a tank drone costs: its collect point's and its own. */
    public static final int TANK_COST = 2;
    /** The chunks a miner costs: its mine point's and its own. */
    public static final int MINER_COST = 2;
    /** The chunks a ferry costs: its own. */
    public static final int FERRY_COST = 1;

    /**
     * A drone a core might keep: its id, the chunk it is in now, its point's chunk (a tank drone's collect point or a miner's mine point;
     * null for a ferry) and its squared distance from the core.
     */
    public record Drone(UUID id, long chunk, @Nullable Long pointChunk, double distanceSq) {
        /** The chunks it costs: its point's and its own, or its own alone. */
        public int cost() {
            return pointChunk == null ? FERRY_COST : TANK_COST;
        }
    }

    /**
     * Whether a drone whose destination is {@code destination} works for the station: aboard {@code coreShip} when the core is on a ship
     * ({@code destinationShip} is the ship the destination's block is on, null in the world), else in {@code coreChunk}, in the world.
     */
    public static boolean atStation(@Nullable BlockPos destination, @Nullable UUID destinationShip, @Nullable UUID coreShip, long coreChunk) {
        if (destination == null) {
            return false;
        }
        if (coreShip != null) {
            return coreShip.equals(destinationShip);
        }
        return destinationShip == null && ChunkPos.asLong(destination.getX() >> 4, destination.getZ() >> 4) == coreChunk;
    }

    /**
     * The chunks a drone costs the station, 0 when it is not kept: {@link #TANK_COST} for a tank drone (it collects, and its destination is
     * the station's), {@link #MINER_COST} for a miner (it mines, its destination the station's), {@link #FERRY_COST} for a ferry (a source, no collect or mine point, its destination the station's and its source at
     * a station with a Station Core, this one or another).
     */
    public static int cost(boolean destinationHere, boolean collects, boolean mines, boolean hasSource, boolean sourceCored) {
        if (!destinationHere) {
            return 0;
        }
        if (collects) {
            return TANK_COST;
        }
        if (mines) {
            return MINER_COST;
        }
        return hasSource && sourceCored ? FERRY_COST : 0;
    }

    /** The drones kept when none was kept before: {@link #choose(Collection, int, Set)} with no last look. */
    public static List<Drone> choose(Collection<Drone> drones, int cap) {
        return choose(drones, cap, Set.of());
    }

    /**
     * The drones kept: those the last look kept ({@code keptBefore}) first, then the nearest (ties by id, so a look always picks the same),
     * while their chunks and the core's fit in {@code cap}. A drone kept stays kept while it still fits, so one left out that drifts
     * closer never pushes out a drone at work, whose chunks would be let go mid-route.
     */
    public static List<Drone> choose(Collection<Drone> drones, int cap, Set<UUID> keptBefore) {
        List<Drone> sorted = new ArrayList<>(drones);
        sorted.sort(Comparator.comparing((Drone drone) -> !keptBefore.contains(drone.id()))
                .thenComparingDouble(Drone::distanceSq).thenComparing(Drone::id));
        List<Drone> kept = new ArrayList<>();
        int room = cap - 1;
        for (Drone drone : sorted) {
            if (drone.cost() <= room) {
                kept.add(drone);
                room -= drone.cost();
            }
        }
        return List.copyOf(kept);
    }

    /** The chunks a station keeps: the core's own, and each kept drone's and its point's. */
    public static LongSet chunks(long coreChunk, Collection<Drone> kept) {
        LongSet chunks = new LongOpenHashSet();
        chunks.add(coreChunk);
        for (Drone drone : kept) {
            chunks.add(drone.chunk());
            if (drone.pointChunk() != null) {
                chunks.add(drone.pointChunk().longValue());
            }
        }
        return chunks;
    }
}
