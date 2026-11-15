package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.VesselSensorBlockEntity;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A Vessel Sensor that a computer listens to (CC track, item 10, the owner's answer of 2026-11-14: "a {@code listen()} event for vessels
 * coming into range"). Every {@link Config#VESSEL_SENSOR_CHECK_TICKS} ticks each listened-to sensor checks which vessels are in reach, as
 * {@link VesselSensorPeripheral#scan()} would and for a scan's energy, and tells its computers who came in ({@link CCEventBridge#VESSEL_ENTERED})
 * and who went out or is gone ({@link CCEventBridge#VESSEL_LEFT}). A check without the energy is not made, and the computers hear
 * {@link CCEventBridge#VESSEL_SENSOR_UNPOWERED} once until a check goes through again; what changed meanwhile is told at that check. The first
 * computer to listen sets what the sensor starts from, the vessels in reach then, at no cost. A sensor whose chunk is not loaded waits, and
 * no chunk is loaded for it. Kept in memory only, like the listeners ({@link ListeningComputers}): nothing here is saved.
 */
public final class VesselSensorWatch {
    /** The vessels each listened-to sensor saw at its last check, nearest first: id to name. */
    private static final Map<GlobalPos, Map<String, String>> SEEN = new ConcurrentHashMap<>();
    /** The sensors whose computers were told of a refused check, until a check goes through. */
    private static final Set<GlobalPos> UNPOWERED = ConcurrentHashMap.newKeySet();

    private VesselSensorWatch() {}

    /** {@link ListeningComputers#listen} for a sensor, which also starts its watch from the vessels in reach now. */
    static boolean listen(ServerLevel level, BlockPos pos, IComputerAccess computer) {
        boolean added = ListeningComputers.listen(level, pos, computer);
        GlobalPos place = GlobalPos.of(level.dimension(), pos.immutable());
        if (!SEEN.containsKey(place)) {
            SEEN.put(place, inReach(level, pos).names());
        }
        return added;
    }

    /** {@link ListeningComputers#stop} for a sensor; with no computer left, its watch ends. */
    static boolean stop(Level level, BlockPos pos, IComputerAccess computer) {
        boolean removed = ListeningComputers.stop(level, pos, computer);
        if (ListeningComputers.count(level, pos) == 0) {
            forget(GlobalPos.of(level.dimension(), pos.immutable()));
        }
        return removed;
    }

    /** How many sensors are watched: for tests. */
    public static int watched() {
        return SEEN.size();
    }

    private static void forget(GlobalPos place) {
        SEEN.remove(place);
        UNPOWERED.remove(place);
    }

    /** The vessels in reach of the sensor at {@code pos}, nearest first, with their names and distances. */
    private record Reach(Map<String, String> names, Map<String, Double> distances) {}

    private static Reach inReach(ServerLevel level, BlockPos pos) {
        Map<String, String> names = new LinkedHashMap<>();
        Map<String, Double> distances = new LinkedHashMap<>();
        Vec3 from = Ships.worldCentre(level, pos);
        if (from != null) {
            List<Map<String, Object>> tables = VesselReadings.contacts(com.voidreclaimer.station.VesselContacts.inReach(level, pos, from), from, Config.VESSEL_SENSOR_RANGE.get());
            for (Map<String, Object> table : tables) {
                String id = (String) table.get("id");
                names.put(id, (String) table.get("name"));
                distances.put(id, (Double) table.get("distance"));
            }
        }
        return new Reach(names, distances);
    }

    @SubscribeEvent
    static void onTickEnd(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (SEEN.isEmpty() || server.getTickCount() % Math.max(1, Config.VESSEL_SENSOR_CHECK_TICKS.get()) != 0) {
            return;
        }
        for (GlobalPos place : List.copyOf(SEEN.keySet())) {
            ServerLevel level = server.getLevel(place.dimension());
            if (level == null || ListeningComputers.count(level, place.pos()) == 0) {
                forget(place);
            } else if (level.isLoaded(place.pos())) {
                if (level.getBlockEntity(place.pos()) instanceof VesselSensorBlockEntity sensor) {
                    check(level, place, sensor);
                } else {
                    // The sensor is gone: its computers have nothing to hear.
                    forget(place);
                }
            }
        }
    }

    /** One check of a listened-to sensor: it pays a scan's energy, or says once that it cannot, and tells what changed. */
    private static void check(ServerLevel level, GlobalPos place, VesselSensorBlockEntity sensor) {
        BlockPos pos = place.pos();
        if (!sensor.spendScan()) {
            if (UNPOWERED.add(place)) {
                ListeningComputers.queue(level, pos, CCEventBridge.VESSEL_SENSOR_UNPOWERED, sensor.scanCost(), sensor.storedEnergy());
            }
            return;
        }
        UNPOWERED.remove(place);
        Map<String, String> before = SEEN.getOrDefault(place, Map.of());
        Reach now = inReach(level, pos);
        VesselReadings.Changes changes = VesselReadings.changes(before, now.names());
        for (String id : changes.entered()) {
            ListeningComputers.queue(level, pos, CCEventBridge.VESSEL_ENTERED, id, now.names().get(id), now.distances().get(id));
        }
        for (String id : changes.left()) {
            ListeningComputers.queue(level, pos, CCEventBridge.VESSEL_LEFT, id, before.get(id));
        }
        SEEN.put(place, now.names());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SEEN.clear();
        UNPOWERED.clear();
    }
}
