package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.ship.ShipSample;
import com.voidreclaimer.flight.GForce;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The G-force a vessel's blocks feel (block wear PR 9a, measured before anything wears by it): once a tick, after {@link ShipHistory}
 * has its sample, each loaded ship's reading is the most any of its blocks is pulled over the last tick
 * ({@link ShipKinematics#furthestPull}, at its furthest corner from its centre of mass), in g as a body's meter reads it (1 g is
 * vanilla's gravity, {@link GForce#G}). A black hole's pull, which pulls every block alike, is taken out, as a body falling with a field
 * feels nothing; Earth's own gravity (Sable's, a third of a g) is not, so a ship falling there reads about 0.3 g and one hovering 0. The
 * load follows the reading as a body's does ({@link GForce#load}, config {@code gforce.riseSeconds} and {@code fallSeconds}), so a crash's
 * one tick barely moves it and a long hard turn does. Kept while the ship is loaded, never saved: {@code debug gforce ship} shows it, and
 * a ship's peak is logged when it goes (at debug level, {@code [shipg]}), which is how normal flight, docking and the autopilot were
 * measured. A speed or spin given on purpose ({@link #reset}: the debug commands and scenes, and deliberate moves, which set one in a
 * tick) is not read as a push: a ship given 20 blocks a second from rest would read 12 g for a tick.
 */
public final class ShipG {
    /** One g in blocks a second squared: {@link GForce#G} is in blocks a tick squared. */
    public static final double G_PER_SECOND_SQUARED = GForce.G * ShipKinematics.TICKS_PER_SECOND * ShipKinematics.TICKS_PER_SECOND;

    /** What a ship's blocks feel: this tick's reading, the load, the most of each since it was first read, and how far its furthest block is. */
    public static final class Reading {
        double reading;
        double load;
        double peakReading;
        double peakLoad;
        long peakLoadTick;
        /** Where its centre of mass was at its highest load. */
        Vec3 peakLoadAt = Vec3.ZERO;
        double reach = Double.NaN;
        long reachTick = Long.MIN_VALUE;
        long since = Long.MIN_VALUE;
        @Nullable
        String name;

        public double reading() {
            return reading;
        }

        public double load() {
            return load;
        }

        public double peakReading() {
            return peakReading;
        }

        public double peakLoad() {
            return peakLoad;
        }

        /** The game tick of the highest load. */
        public long peakLoadTick() {
            return peakLoadTick;
        }

        /** How far its furthest corner is from its centre of mass, in blocks, as last measured. */
        public double reach() {
            return reach;
        }

        /** The game tick it was first read at. */
        public long since() {
            return since;
        }
    }

    /** How often a ship's reach is measured again, in ticks: its blocks change seldom, and its box is turned with it. */
    static final int REACH_TICKS = 20;

    private static final Map<LevelAccessor, Map<UUID, Reading>> LEVELS = new ConcurrentHashMap<>();
    /** What fields gave each ship's every block this tick, in blocks a second, from the ship layer's steps; taken as it is read. */
    private static final Map<LevelAccessor, Map<UUID, Vec3>> FIELDS = new WeakHashMap<>();
    /** How many ticks after a speed or spin set on purpose nothing is read: Sable's physics gives a ship the new speed a tick or two later. */
    static final int RESET_TICKS = 3;
    /** The last game tick each ship set on purpose is read as still, by Sable's id: its change of speed is not a push. */
    private static final Map<LevelAccessor, Map<UUID, Long>> RESETS = new WeakHashMap<>();

    private ShipG() {}

    /** A step of the ship layer gave {@code ship} {@code change} in speed, as a field that pulls every block alike: not felt. */
    public static synchronized void fieldPulled(ServerLevel level, ServerSubLevel ship, Vec3 change) {
        if (change.lengthSqr() == 0.0) {
            return;
        }
        FIELDS.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).merge(ship.getUniqueId(), change, Vec3::add);
    }

    /**
     * {@code ship} was just given a speed or spin, or a place, on purpose (a debug command or scene, or a deliberate move such as the orbit
     * catch-up's or a jump's): its change of speed over the next few ticks is not a push on its blocks, so its reading stays 0 for them and
     * its load runs down as it does with no push. A real hit in those ticks is not read either: this is for deliberate moves only.
     */
    public static synchronized void reset(ServerSubLevel ship) {
        if (ship.getLevel() instanceof ServerLevel level) {
            RESETS.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).put(ship.getUniqueId(), level.getGameTime() + RESET_TICKS);
        }
    }

    /** Whether {@code id} was set on purpose within the last {@link #RESET_TICKS} ticks of {@code tick}; a spent one is forgotten. */
    private static synchronized boolean setOnPurpose(ServerLevel level, UUID id, long tick) {
        Map<UUID, Long> resets = RESETS.get(level);
        Long until = resets == null ? null : resets.get(id);
        if (until == null) {
            return false;
        }
        if (tick > until) {
            resets.remove(id);
            return false;
        }
        return true;
    }

    private static synchronized Map<UUID, Vec3> takeFields(ServerLevel level) {
        Map<UUID, Vec3> fields = FIELDS.remove(level);
        return fields == null ? Map.of() : fields;
    }

    /** Reads every ship of {@code level} from its last two samples: called by {@link ShipHistory} right after it takes this tick's. */
    static void step(ServerLevel level) {
        Map<UUID, Vec3> fields = takeFields(level);
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        Map<UUID, Reading> ships = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        Set<UUID> here = new HashSet<>();
        long tick = level.getGameTime();
        double rise = GForce.share(Config.GFORCE_RISE_SECONDS.get());
        double fall = GForce.share(Config.GFORCE_FALL_SECONDS.get());
        for (SubLevel any : container.getAllSubLevels()) {
            if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            UUID id = ship.getUniqueId();
            ShipSample now = ShipHistory.ago(level, id, 0);
            ShipSample before = ShipHistory.ago(level, id, 1);
            if (now == null || now.tick() != tick) {
                continue;
            }
            here.add(id);
            Reading read = ships.computeIfAbsent(id, key -> new Reading());
            if (read.since == Long.MIN_VALUE) {
                read.since = tick;
            }
            read.name = ship.getName();
            if (before == null || now.tick() - before.tick() != 1) {
                continue; // its first tick, or back after a gap: no change to read
            }
            if (Double.isNaN(read.reach) || tick - read.reachTick >= REACH_TICKS) {
                read.reach = reach(ship, now.centreOfMass());
                read.reachTick = tick;
            }
            double pull = setOnPurpose(level, id, tick) ? 0.0
                    : ShipKinematics.furthestPull(before.linear(), now.linear(), before.angular(), now.angular(),
                            fields.getOrDefault(id, Vec3.ZERO), 1.0 / ShipKinematics.TICKS_PER_SECOND, read.reach);
            read.reading = pull / G_PER_SECOND_SQUARED;
            read.load = GForce.load(read.load, read.reading, rise, fall);
            read.peakReading = Math.max(read.peakReading, read.reading);
            if (read.load > read.peakLoad) {
                read.peakLoad = read.load;
                read.peakLoadTick = tick;
                read.peakLoadAt = now.centreOfMass();
            }
        }
        ships.entrySet().removeIf(entry -> {
            if (here.contains(entry.getKey())) {
                return false;
            }
            logPeaks(level, entry.getKey(), entry.getValue(), tick);
            return true;
        });
    }

    /** The debug line a ship's peaks are measured by ({@code [shipg]}), as it goes or its level unloads. */
    private static void logPeaks(ServerLevel level, UUID id, Reading gone, long tick) {
        VoidReclaimer.LOGGER.debug("[shipg] ship {} ({}) left {}: peak reading {} g, peak load {} g at tick {} at {} {} {}, read from tick {} to {}",
                id.toString().substring(0, 8), gone.name, level.dimension().location(), round(gone.peakReading), round(gone.peakLoad),
                gone.peakLoadTick, Math.round(gone.peakLoadAt.x), Math.round(gone.peakLoadAt.y), Math.round(gone.peakLoadAt.z), gone.since, tick);
    }

    /** How far the furthest corner of {@code ship}'s blocks is from {@code centre}, its centre of mass in the world, in blocks. */
    static double reach(ServerSubLevel ship, Vec3 centre) {
        var box = ship.getPlot().getBoundingBox();
        Vec3 local = ship.logicalPose().transformPositionInverse(centre);
        // The plot's box holds its blocks by their lowest corners, so its far side is a block on.
        return ShipSweep.farthest(new Vector3d(local.x, local.y, local.z),
                new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1));
    }

    /** What {@code ship}'s blocks feel, or null before it has been read. */
    @Nullable
    public static Reading of(ServerLevel level, UUID ship) {
        Map<UUID, Reading> ships = LEVELS.get(level);
        return ships == null ? null : ships.get(ship);
    }

    /** Every ship read in {@code level}, by Sable's id. */
    public static Map<UUID, Reading> all(ServerLevel level) {
        Map<UUID, Reading> ships = LEVELS.get(level);
        return ships == null ? Map.of() : Map.copyOf(ships);
    }

    /** What {@code debug gforce ship} says of {@code ship}. */
    public static List<String> lines(ServerLevel level, ServerSubLevel ship) {
        Reading read = of(level, ship.getUniqueId());
        String name = ship.getName() == null ? ship.getUniqueId().toString().substring(0, 8) : ship.getName();
        if (read == null) {
            return List.of("Vessel " + name + ": not read yet");
        }
        long now = level.getGameTime();
        return List.of(
                "Vessel " + name + ": its furthest block " + round(read.reach) + " blocks from its centre of mass",
                "Reading " + round(read.reading) + " g, load " + round(read.load) + " g (gforce.riseSeconds " + Config.GFORCE_RISE_SECONDS.get()
                        + ", fallSeconds " + Config.GFORCE_FALL_SECONDS.get() + ")",
                "Since read (" + (now - read.since) / 20 + " s): peak reading " + round(read.peakReading) + " g, peak load " + round(read.peakLoad)
                        + " g " + (now - read.peakLoadTick) / 20 + " s ago");
    }

    private static String round(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    /** Forgets a level's ships as it unloads, logging each one's peaks as {@link #step} does a ship that goes. */
    static void forget(LevelAccessor level) {
        Map<UUID, Reading> ships = LEVELS.remove(level);
        if (ships != null && level instanceof ServerLevel server) {
            ships.forEach((id, gone) -> logPeaks(server, id, gone, server.getGameTime()));
        }
        synchronized (ShipG.class) {
            FIELDS.remove(level);
            RESETS.remove(level);
        }
    }
}
