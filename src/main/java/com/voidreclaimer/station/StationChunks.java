package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.DroneIndex;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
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
import net.neoforged.neoforge.event.entity.EntityEvent;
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
 *
 * <p>Within the cap a core also keeps its drones working ({@link KeptDrones}): its tank drones' collect points, its miners' mine points,
 * and the chunk each tank drone, miner and ferry between Cored stations is in, found in the saved drone index ({@link DroneIndex}), so a drone already stopped in a
 * chunk nobody loads is woken. A kept drone's chunk follows it the moment it flies into the next one ({@link #onEnteringSection}), so it
 * never stops at the edge of what is held.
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
    /** Per level, what each station's core last chose to keep: its own chunk and its kept drones, by drone id. */
    private static final Map<ResourceKey<Level>, Map<UUID, Plan>> PLANS = new HashMap<>();
    /** Per level, the station each kept drone is kept by. */
    private static final Map<ResourceKey<Level>, Map<UUID, UUID>> FOLLOWING = new HashMap<>();

    /** A core's choice: its own chunk, the drones it keeps, each as it was last seen, and those of its own that did not fit under the cap. */
    private record Plan(long coreChunk, Map<UUID, KeptDrones.Drone> drones, List<KeptDrones.Drone> leftOut) {
        LongSet chunks() {
            return KeptDrones.chunks(coreChunk, drones.values());
        }
    }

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

    /** The helper drones {@code station}'s core keeps working, by id, as its last look chose them (none for a station not held). */
    public static Set<UUID> keptDrones(ServerLevel level, UUID station) {
        Map<UUID, Plan> plans = PLANS.get(level.dimension());
        Plan plan = plans == null ? null : plans.get(station);
        return plan == null ? Set.of() : Set.copyOf(plan.drones().keySet());
    }

    /** The drones that work for {@code station} but did not fit under the cap at its core's last look, for {@code debug tickets}. */
    public static List<KeptDrones.Drone> leftOut(ServerLevel level, UUID station) {
        Map<UUID, Plan> plans = PLANS.get(level.dimension());
        Plan plan = plans == null ? null : plans.get(station);
        return plan == null ? List.of() : plan.leftOut();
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
        forgetPlan(level.dimension(), station);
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
        long coreChunk = ChunkPos.asLong(SectionPos.blockToSectionCoord(world.x), SectionPos.blockToSectionCoord(world.z));
        UUID coreShip = ship == null ? null : ship.getUniqueId();
        List<KeptDrones.Drone> working = candidates(level, world, coreShip, coreChunk);
        List<KeptDrones.Drone> kept = KeptDrones.choose(working, Config.STATION_LOADED_CHUNKS.get(), keptDrones(level, station));
        forgetPlan(level.dimension(), station);
        Plan plan = new Plan(coreChunk, new LinkedHashMap<>(), working.stream().filter(drone -> !kept.contains(drone)).toList());
        Map<UUID, UUID> following = FOLLOWING.computeIfAbsent(level.dimension(), key -> new HashMap<>());
        for (KeptDrones.Drone drone : kept) {
            plan.drones().put(drone.id(), drone);
            following.put(drone.id(), station);
        }
        PLANS.computeIfAbsent(level.dimension(), key -> new HashMap<>()).put(station, plan);
        keep(level, station, plan.chunks());
        if (ship != null) {
            ShipTickets.hold(level, ship, station);
        }
        // A core carried to another ship (a split, a contraption) leaves its old ship's hold behind: let that go.
        ShipTickets.releaseElsewhere(level, station, ship == null ? null : ship.getUniqueId());
    }

    /** The drones in the saved index that work for the station whose core is at {@code core}, each where it is now. */
    private static List<KeptDrones.Drone> candidates(ServerLevel level, Vec3 core, @Nullable UUID coreShip, long coreChunk) {
        List<KeptDrones.Drone> drones = new java.util.ArrayList<>();
        for (DroneIndex.Row row : DroneIndex.of(level.getServer()).rows()) {
            if (!row.dimension().equals(level.dimension())) {
                continue;
            }
            // A loaded drone knows the ship each link was made on: a gone ship's plot goes to another ship, and a link names no block of that one.
            HelperDrone loaded = level.getEntity(row.drone()) instanceof HelperDrone drone ? drone : null;
            HelperLinks links = loaded == null ? row.links() : loaded.linksWithShips();
            if (!links.fitDimension(level.dimension())) {
                // Its ship took it through the Atmospheric Portal: it holds still, and its links' numbers name other places here.
                continue;
            }
            BlockPos destination = links.destination().orElse(null);
            if (!KeptDrones.atStation(destination, destination == null ? null : shipOf(level, links, destination), coreShip, coreChunk)) {
                continue;
            }
            boolean sourceCored = links.source().map(source -> cored(level, source, shipOf(level, links, source))).orElse(false);
            int cost = KeptDrones.cost(true, links.collect().isPresent(), links.mine().isPresent(), links.source().isPresent(), sourceCored);
            if (cost == 0) {
                continue;
            }
            // A loaded drone is where it is now; an unloaded one where the index last saw it, a chunk behind at most.
            Vec3 at = loaded != null ? loaded.position() : row.place();
            // A point aboard a ship (a rock fragment, say) is held where the ship is in the world, never by its plot chunk; one whose
            // ship is not loaded, or gone, holds no chunk, and the drone costs its own chunk alone.
            Long point = links.collect().or(links::mine).filter(spot -> onItsShip(level, links, spot)).map(spot -> Ships.worldCentre(level, spot))
                    .map(spot -> ChunkPos.asLong(SectionPos.blockToSectionCoord(spot.x), SectionPos.blockToSectionCoord(spot.z))).orElse(null);
            drones.add(new KeptDrones.Drone(row.drone(), ChunkPos.asLong(SectionPos.blockToSectionCoord(at.x), SectionPos.blockToSectionCoord(at.z)),
                    point, at.distanceToSqr(core)));
        }
        return drones;
    }

    /** Whether the ship at a link's block now is the one the link was made on; true in the world, and where no ship was kept. Reads no chunk. */
    private static boolean onItsShip(ServerLevel level, HelperLinks links, BlockPos pos) {
        UUID saved = links.ships().get(pos);
        return saved == null || Ships.sameShipAt(level, pos, saved);
    }

    /** The ship a link's block is on: the one the drone saved for it, else the one there now; null in the world. Reads no chunk. */
    @Nullable
    private static UUID shipOf(ServerLevel level, HelperLinks links, BlockPos pos) {
        UUID saved = links.ships().get(pos);
        return saved != null ? saved : Ships.idAt(level, pos);
    }

    /** Whether a Station Core is at the station of a block at {@code pos}: aboard its ship, or in the world in its chunk. */
    private static boolean cored(ServerLevel level, BlockPos pos, @Nullable UUID ship) {
        long chunk = ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
        for (StationHeart heart : Stations.hearts(level)) {
            if (heart instanceof StationCoreBlockEntity core
                    && KeptDrones.atStation(pos, ship, Ships.idAt(level, core.getBlockPos()), ChunkPos.asLong(core.getBlockPos().getX() >> 4,
                            core.getBlockPos().getZ() >> 4))) {
                return true;
            }
        }
        return false;
    }

    private static void forgetPlan(ResourceKey<Level> dimension, UUID station) {
        Map<UUID, Plan> plans = PLANS.get(dimension);
        Plan old = plans == null ? null : plans.remove(station);
        Map<UUID, UUID> following = FOLLOWING.get(dimension);
        if (old != null && following != null) {
            old.drones().keySet().forEach(drone -> following.remove(drone, station));
        }
    }

    /** A kept drone has flown into another chunk: its station keeps that one now, before it can stop at the edge of the old. */
    @SubscribeEvent
    static void onEnteringSection(EntityEvent.EnteringSection event) {
        if (!event.didChunkChange() || !(event.getEntity() instanceof HelperDrone drone) || !(drone.level() instanceof ServerLevel level)) {
            return;
        }
        Map<UUID, UUID> following = FOLLOWING.get(level.dimension());
        UUID station = following == null ? null : following.get(drone.getUUID());
        Map<UUID, Plan> plans = PLANS.get(level.dimension());
        Plan plan = station == null || plans == null ? null : plans.get(station);
        KeptDrones.Drone was = plan == null ? null : plan.drones().get(drone.getUUID());
        if (was == null) {
            return;
        }
        long chunk = ChunkPos.asLong(event.getNewPos().x(), event.getNewPos().z());
        plan.drones().put(was.id(), new KeptDrones.Drone(was.id(), chunk, was.pointChunk(), was.distanceSq()));
        keep(level, station, plan.chunks());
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
                    forgetPlan(level.dimension(), station);
                    ShipTickets.releaseElsewhere(level, station, null);
                }
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        HELD.clear();
        MISSED.clear();
        PLANS.clear();
        FOLLOWING.clear();
    }
}
