package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.ShipResumeEvent;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * A ship that comes back moves as it did when it went (config {@code ships.resumeSpeeds}, the owner's ask of 2026-11-08), a step of
 * {@link ShipLayer}. Sable freezes a ship whose chunks unload and wakes it where it was when they load again, but with about 90% of its
 * speed (measured: 24.65 to 22.17 blocks a second), so an orbiting station sank a little every time its chunks came and went, and on
 * every restart. Before each physics step, ahead of the sweep, so the sweep, contacts and the step all see the true speeds, a ship that
 * was away gets back the speeds it ended its last step with, if it came back where they were taken; an addon may change or cancel that
 * ({@link ShipResumeEvent}). After each step, every ship's speeds and place are remembered. The speeds are kept in the level's saved data ({@link Data}), written at the moment the level saves, so
 * they match the pose Sable saves with them; a speed a second old would point an orbiting ship the wrong way. A ship Sable removes for
 * good ({@link SubLevelRemovalReason#REMOVED}) is forgotten at the end of the next step, after every ship is remembered, so a removal
 * in the middle of a step can't be written straight back; one that only unloads keeps its speeds. {@link ShipSpeeds} is the pure part.
 */
public final class ShipResume {
    private static final String NAME = "void_reclaimer_ship_speeds";
    /** Ticks between two notes of how a ship looks (its size, whether it is a rock): it changes as it is built on or mined. */
    private static final int LOOK_EVERY = 100;

    /** Ships removed for good since the last step ended, by level. */
    private static final Map<ServerLevel, Set<UUID>> REMOVED = Collections.synchronizedMap(new WeakHashMap<>());

    private ShipResume() {}

    /** Called when the mod is constructed: Sable says which ships are removed for good, and which only unload. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        if (reason == SubLevelRemovalReason.REMOVED) {
                            REMOVED.computeIfAbsent(server, key -> ConcurrentHashMap.newKeySet()).add(ship.getUniqueId());
                        }
                    }
                });
            }
        });
    }

    /** The level's remembered speeds, as saved data so they are written when the level saves. */
    static final class Data extends SavedData {
        final ShipSpeeds speeds;

        Data(ShipSpeeds speeds) {
            this.speeds = speeds;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            return speeds.save().merge(tag);
        }

        /** Saved whenever it holds any: the speeds change every step. A level with no ships writes nothing. */
        @Override
        public boolean isDirty() {
            return speeds.size() > 0;
        }
    }

    private static final SavedData.Factory<Data> FACTORY = new SavedData.Factory<>(() -> new Data(new ShipSpeeds()),
            (tag, registries) -> new Data(ShipSpeeds.load(tag)), null);

    static ShipSpeeds of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME).speeds;
    }

    /** Every ship of {@code level} that has remembered speeds, loaded or not: all it has had, less those removed for good. */
    public static Set<UUID> known(ServerLevel level) {
        return of(level).known();
    }

    /**
     * Whether the ship {@code ship} is in {@code level}, loaded or put away: {@link #known}, less one removed since the last step, such as a
     * ship that has just docked or left through a portal.
     */
    public static boolean about(ServerLevel level, UUID ship) {
        Set<UUID> removed = REMOVED.get(level);
        return known(level).contains(ship) && (removed == null || !removed.contains(ship));
    }

    /**
     * Whether the loaded {@code ship} in {@code level} has yet to wake with its remembered row ({@link ShipSpeeds#waitsToArrive}): its
     * catch-up, if it is owed one, has not been planned yet. False with {@code resumeSpeeds} off, when no row is handed back.
     */
    public static boolean waking(ServerLevel level, UUID ship) {
        return Config.SHIP_RESUME_SPEEDS.get() && of(level).waitsToArrive(ship);
    }

    /**
     * Before a step: a ship that was away, and has speeds remembered from where it is now, gets them back. Asked again after the step
     * for a ship whose body wasn't ready before it; it never gets them twice. Each way it wakes with its row, the catch-up hears of it
     * ({@link ShipCatchUp#woke}); with {@code resumeSpeeds} off there is none, as its speeds are Sable's.
     */
    static void arrive(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle) {
        var back = of(level).arrived(ship.getUniqueId());
        if (back.isEmpty() || !Config.SHIP_RESUME_SPEEDS.get()) {
            return;
        }
        ShipSpeeds.Speeds speeds = back.get();
        Vector3d at = ship.logicalPose().position();
        if (!ShipSpeeds.samePlace(speeds, at.x, at.y, at.z)) {
            // It keeps Sable's 90%: counted for debug orbit, and said once in the log, so a station that sinks can be traced.
            double off = ShipSpeeds.distance(speeds, at.x, at.y, at.z);
            of(level).missed(ship.getUniqueId(), off);
            com.voidreclaimer.VoidReclaimer.LOGGER.info("Ship {} woke {} blocks from where its speeds were taken, so it keeps the speed Sable woke it with",
                    ship.getUniqueId(), String.format(java.util.Locale.ROOT, "%.2f", off));
            ShipCatchUp.woke(level, ship, speeds, false, false);
            return;
        }
        Vec3 wantLinear = new Vec3(speeds.vx(), speeds.vy(), speeds.vz());
        Vec3 wantAngular = new Vec3(speeds.wx(), speeds.wy(), speeds.wz());
        // A handler that threw, or gave a speed that isn't a number, may have left anything in the event: the ship gets what it went with.
        ShipResumeEvent event = ShipEvents.ask(new ShipResumeEvent(level, ship.getUniqueId(), wantLinear, wantAngular), "the ship gets the speeds it went with");
        if (event == null) {
            event = new ShipResumeEvent(level, ship.getUniqueId(), wantLinear, wantAngular);
        }
        if (event.isCanceled()) {
            ShipCatchUp.woke(level, ship, speeds, true, true);
            return;
        }
        Vector3d linear = handle.getLinearVelocity(new Vector3d());
        Vector3d angular = handle.getAngularVelocity(new Vector3d());
        handle.addLinearAndAngularVelocity(new Vector3d(event.getLinear().x, event.getLinear().y, event.getLinear().z).sub(linear),
                new Vector3d(event.getAngular().x, event.getAngular().y, event.getAngular().z).sub(angular));
        ShipCatchUp.woke(level, ship, speeds, true, false);
    }

    /** Last in a step: what the ship goes on with, and where it is. */
    static void remember(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle) {
        Vector3d linear = handle.getLinearVelocity(new Vector3d());
        Vector3d angular = handle.getAngularVelocity(new Vector3d());
        Vector3d at = ship.logicalPose().position();
        // Stamped with the game tick, for the catch-up (n1129d-bh5-catch-up): one still behind is stamped as much earlier, so if it
        // unloads again before it caught up, the whole time is owed when it comes back.
        ShipSpeeds.Speeds speeds = new ShipSpeeds.Speeds(linear.x, linear.y, linear.z, angular.x, angular.y, angular.z, at.x, at.y, at.z,
                ShipCatchUp.stamp(level, ship.getUniqueId(), level.getGameTime()));
        if (ShipSpeeds.finite(speeds)) {
            // A station's row is pinned: never evicted for room, however long it is away (n1129d-bh5-pin-speeds).
            of(level).seen(ship.getUniqueId(), speeds, com.voidreclaimer.station.StationAssembly.isStation(ship));
            if (level.getGameTime() % LOOK_EVERY == 0 || !of(level).hasLook(ship.getUniqueId())) {
                var box = ship.boundingBox();
                double across = Math.max(box.maxX() - box.minX(), Math.max(box.maxY() - box.minY(), box.maxZ() - box.minZ()));
                of(level).looked(ship.getUniqueId(), new ShipSpeeds.Look((float) across, com.voidreclaimer.flight.InteriorSpeedLimit.isRock(ship.getName())));
            }
        }
    }

    /** The ships put away within {@code reach} blocks of {@code from} in {@code level}, where they were when last seen ({@link ShipSpeeds#stored}). Loads nothing. */
    public static java.util.List<ShipSpeeds.Stored> stored(ServerLevel level, Vec3 from, double reach) {
        var ships = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
        return ships == null ? java.util.List.of() : of(level).stored(from.x, from.y, from.z, reach, id -> ships.getSubLevel(id) != null);
    }

    /** The speeds remembered for {@code ship} in {@code level}, which it would come back with, for a readout ({@code debug orbit}). */
    public static java.util.Optional<ShipSpeeds.Speeds> remembered(ServerLevel level, UUID ship) {
        return of(level).remembered(ship);
    }

    /**
     * Keeps {@code ship}'s remembered speeds in {@code level} pinned for good: it has a chunk ticket ({@code ship/ShipTickets}), so once
     * the ticket is gone and it unloads, its row is not evicted for room (the owner's answer n1129h-pin-ticketed).
     */
    public static void keepPinned(ServerLevel level, UUID ship) {
        of(level).keepPinned(ship);
    }

    /**
     * Whether {@code ship}'s remembered speeds in {@code level} are pinned, never evicted for room: a station's (n1129d-bh5-pin-speeds), or a
     * ship's that has had Sable's force-load ticket ({@code ShipTickets.hold}; n1129h-pin-ticketed).
     */
    public static boolean pinned(ServerLevel level, UUID ship) {
        return of(level).isPinned(ship);
    }

    /**
     * What {@code debug speeds} says of {@code level}'s remembered rows ({@link ShipSpeeds#readout}, read only), up to {@code most} rows,
     * each ship named by its vessel's name when it is loaded and by the start of its id when not.
     */
    public static java.util.List<String> speedsReadout(ServerLevel level, int most) {
        var ships = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
        return of(level).readout(level.getGameTime(), id -> {
            var ship = ships == null ? null : ships.getSubLevel(id);
            return ship != null && ship.getName() != null ? ship.getName() : id.toString().substring(0, 8);
        }, most);
    }

    /** How many ships have woken away from their rows in {@code level} since it was loaded, keeping Sable's 90% ({@link ShipSpeeds#missed}). */
    public static int wakesAway(ServerLevel level) {
        return of(level).misses();
    }

    /** The last ships to wake away from their rows in {@code level}, the latest first. */
    public static java.util.List<ShipSpeeds.Miss> lastWakesAway(ServerLevel level) {
        return of(level).recentMisses();
    }

    /** How many ships the level remembers speeds for, loaded or not. */
    public static int remembered(ServerLevel level) {
        return of(level).size();
    }

    /** How many of the rows {@code level} remembers are pinned, never evicted for room ({@link #pinned}). */
    public static int pinnedRows(ServerLevel level) {
        return of(level).pinnedSize();
    }

    /** Whether {@code ship} is kept pinned for good in {@code level}, having had a chunk ticket ({@link #keepPinned}). */
    public static boolean keptPinned(ServerLevel level, UUID ship) {
        return of(level).isKeptPinned(ship);
    }

    /**
     * How {@code ship}'s remembered row in {@code level} is kept, for {@code debug orbit}: "its row pinned for good (it had a chunk ticket)",
     * "its row pinned (a station's)", "its row evictable", or "no row".
     */
    public static String rowKept(ServerLevel level, UUID ship) {
        if (remembered(level, ship).isEmpty()) {
            return "no row";
        }
        if (keptPinned(level, ship)) {
            return "its row pinned for good (it had a chunk ticket)";
        }
        return pinned(level, ship) ? "its row pinned (a station's)" : "its row evictable";
    }

    /** After a step, once every ship is remembered: which ships were there, and the ones removed for good are forgotten. */
    static void endStep(ServerLevel level, Set<UUID> here) {
        ShipSpeeds speeds = of(level);
        speeds.endStep(here);
        Set<UUID> removed = REMOVED.get(level);
        if (removed != null) {
            for (var it = removed.iterator(); it.hasNext(); ) {
                speeds.forget(it.next());
                it.remove();
            }
        }
    }
}
