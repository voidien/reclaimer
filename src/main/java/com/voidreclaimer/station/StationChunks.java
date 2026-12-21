package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A Station Core keeps its station loaded with nobody near (the owner's answer of 2026-12-21, row {@code n1221b-away-loading}): the
 * world chunk the core stands in, ticking, so the drones and machines round it go on working, and, aboard a ship, the ship itself
 * ({@link ShipTickets}), which Sable would otherwise put away. At most {@code station.loadedChunks} chunks a station, 0 none.
 *
 * <p>Chunk tickets are owned by the station's id and saved by NeoForge, so a station is loaded again after a restart. A ticket whose
 * station has gone is let go: a held chunk is loaded, so a core in it would be loaded too, and a station id no loaded core has for
 * {@link #MISSES} checks in a row has gone (broken, or moved off another way). Breaking a core lets go at once.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class StationChunks {
    static final TicketController TICKETS = new TicketController(VoidReclaimer.id("station"), StationChunks::validate);
    /** Ticks between a core's looks at what it should keep loaded, and between the checks for gone stations. */
    static final int CHECK_TICKS = 100;
    /** Checks in a row a held station must be missing before its chunks are let go. */
    public static final int MISSES = 3;
    /** Per level, per station id, the chunks it keeps loaded now. Rebuilt from NeoForge's saved tickets when a level loads. */
    private static final Map<ResourceKey<Level>, Map<UUID, LongSet>> HELD = new HashMap<>();
    /** Per level, per held station id, the checks in a row it has been missing there: a station in two levels counts in each. */
    private static final Map<ResourceKey<Level>, Map<UUID, Integer>> MISSED = new HashMap<>();

    private StationChunks() {}

    /** On the mod bus, from {@link VoidReclaimer}. */
    public static void register(RegisterTicketControllersEvent event) {
        event.register(TICKETS);
    }

    /** NeoForge's saved tickets, when a level loads: every one is kept, and remembered, so a gone station's is let go by the check. */
    private static void validate(ServerLevel level, TicketHelper tickets) {
        Map<UUID, LongSet> held = HELD.computeIfAbsent(level.dimension(), key -> new HashMap<>());
        held.clear();
        tickets.getEntityTickets().forEach((station, set) -> held.put(station, new LongOpenHashSet(set.ticking())));
    }

    /** The chunks station {@code station} keeps loaded in {@code level} now. */
    public static LongSet held(ServerLevel level, UUID station) {
        Map<UUID, LongSet> held = HELD.get(level.dimension());
        LongSet chunks = held == null ? null : held.get(station);
        return chunks == null ? LongSets.EMPTY_SET : LongSets.unmodifiable(chunks);
    }

    /** How many checks in a row no loaded Station Core of {@code station} has been seen in {@code level}: at {@link #MISSES} it is let go. */
    public static int missedChecks(ServerLevel level, UUID station) {
        return missed(level).getOrDefault(station, 0);
    }

    /** Every station id with chunks held in {@code level}, for {@code debug stations}. */
    public static Set<UUID> stations(ServerLevel level) {
        Map<UUID, LongSet> held = HELD.get(level.dimension());
        return held == null ? Set.of() : Set.copyOf(held.keySet());
    }

    /** Sets the chunks {@code station} keeps loaded to {@code wanted}, forcing the new ones and letting go of the rest. */
    public static void keep(ServerLevel level, UUID station, LongSet wanted) {
        Map<UUID, LongSet> held = HELD.computeIfAbsent(level.dimension(), key -> new HashMap<>());
        LongSet now = held.getOrDefault(station, LongSets.EMPTY_SET);
        for (long chunk : now) {
            if (!wanted.contains(chunk)) {
                TICKETS.forceChunk(level, station, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, true);
            }
        }
        for (long chunk : wanted) {
            if (!now.contains(chunk)) {
                TICKETS.forceChunk(level, station, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true, true);
            }
        }
        if (wanted.isEmpty()) {
            held.remove(station);
        } else {
            held.put(station, new LongOpenHashSet(wanted));
        }
    }

    /** Lets go of every chunk {@code station} keeps loaded in {@code level}, and of every ship there it holds. */
    public static void release(ServerLevel level, UUID station) {
        keep(level, station, LongSets.EMPTY_SET);
        missed(level).remove(station);
        ShipTickets.releaseElsewhere(level, station, null);
    }

    private static Map<UUID, Integer> missed(ServerLevel level) {
        return MISSED.computeIfAbsent(level.dimension(), key -> new HashMap<>());
    }

    /** A Station Core's look, every {@link #CHECK_TICKS}: it keeps the chunk it stands in, and its ship, loaded. */
    public static void tickCore(ServerLevel level, BlockPos pos, UUID station) {
        ServerSubLevel ship = Ships.shipAt(level, pos);
        if (ship == null && Ships.inPlots(level, pos)) {
            // A removed ship's plot lingers for a while: a block in it holds nothing.
            return;
        }
        if (Config.STATION_LOADED_CHUNKS.get() <= 0) {
            release(level, station);
            return;
        }
        Vec3 world = Ships.worldCentre(level, pos);
        keep(level, station, LongSet.of(ChunkPos.asLong(SectionPos.blockToSectionCoord(world.x), SectionPos.blockToSectionCoord(world.z))));
        if (ship != null) {
            ShipTickets.hold(level, ship, station);
        }
        // A core carried to another ship (a split, a contraption) leaves its old ship's hold behind: let that go.
        ShipTickets.releaseElsewhere(level, station, ship == null ? null : ship.getUniqueId());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            Map<UUID, LongSet> held = HELD.get(level.dimension());
            if (held == null || held.isEmpty()) {
                continue;
            }
            Set<UUID> there = new HashSet<>();
            for (StationHeart heart : Stations.hearts(level)) {
                if (heart instanceof StationCoreBlockEntity) {
                    there.add(heart.id());
                }
            }
            for (Iterator<Map.Entry<UUID, LongSet>> it = held.entrySet().iterator(); it.hasNext();) {
                Map.Entry<UUID, LongSet> entry = it.next();
                UUID station = entry.getKey();
                Map<UUID, Integer> missed = missed(level);
                if (there.contains(station)) {
                    missed.remove(station);
                    continue;
                }
                if (missed.merge(station, 1, Integer::sum) >= MISSES) {
                    for (long chunk : entry.getValue()) {
                        TICKETS.forceChunk(level, station, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, true);
                    }
                    it.remove();
                    missed.remove(station);
                    ShipTickets.releaseElsewhere(level, station, null);
                }
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        HELD.clear();
        MISSED.clear();
    }
}
