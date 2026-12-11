package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.api.event.ShipCrossedBlackHoleEvent;
import com.voidreclaimer.api.event.ShipEnteredOrbitEvent;
import com.voidreclaimer.api.event.ShipLeftOrbitEvent;
import com.voidreclaimer.ship.motion.ShipEvents;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitPlot;
import com.voidreclaimer.space.OrbitReadout;
import com.voidreclaimer.space.OrbitRules;
import com.voidreclaimer.space.OrbitWatch;
import com.voidreclaimer.station.AnchorHold;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/**
 * Where each loaded vessel stands round the black hole whose pull reaches it (black holes Phase 5, PR "orbit state"): once a second, every
 * vessel of deep space in a black hole's reach, found or not ({@link BlackHolePull#nearest}, as its pull is), is judged on its orbit now
 * ({@link OrbitRules#judge}, from its middle and its speed, as {@code getOrbit} reads them) and fed to its own {@link OrbitWatch}, which
 * waits {@code orbitEnterSeconds} in orbit to count it in and {@code orbitLeaveSeconds} out to count it out, or lets it go at once when its
 * closest pass dips under the edge; a station its Anchor holds, every stop of the last second paid in full, is held at once (only a
 * Station Anchor's hold counts, the owner's answers n1129d-bh5-who-counts, n1129d-bh5-parking-hold and n1129d-bh5-held-partial). In orbit
 * means bound, its closest pass outside the inner band and its farthest inside the reach (n1129d-bh5-reach). A vessel that arrived since
 * the last look (new to its watch, round another black hole, or loaded again: every tick notes which vessels are loaded, so an unload and a
 * load between two looks counts too) is not judged on that look, as its speed may not be its own yet (Sable gives a ship found in a tick 90%
 * of it, and an Anchor's first tick after a load can misread), and nothing new is said of it until it has been judged once. Kept in memory only, by Sable's id: a vessel unloaded, or out of every reach, is forgotten, and judged again from its
 * live speed when it is back (n1129d-bh5-save-state). {@link VesselStanding} is the read side. Coming into orbit and leaving it are told
 * ({@link ShipEnteredOrbitEvent}, {@link ShipLeftOrbitEvent}, n1129d-bh5-orbit-check-event): one left for each entered, when the standing
 * leaves orbit or the vessel is forgotten while in it, never on a server's stop.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleOrbits {
    private static final int EVERY_TICKS = 20;
    /** Each level's watched vessels, by Sable's id. Server thread only. */
    private static final Map<ServerLevel, Map<UUID, Watched>> WATCHED = new WeakHashMap<>();
    /** Each level's loaded vessels, by Sable's id: the last tick each was seen loaded, and the tick it was loaded (again). Server thread only. */
    private static final Map<ServerLevel, Map<UUID, long[]>> PRESENT = new WeakHashMap<>();

    /** One vessel's watch round one black hole, and what its last look saw. */
    private static final class Watched {
        /** The black hole as its last look saw it (its edge grows with its mass); the watch is round the one at its spot. */
        BlackHoles.Hole hole;
        final OrbitWatch watch;
        VesselStanding last;
        long seenAt;
        /** What its last look saw, for the events: its name and orbit. */
        @Nullable
        String name;
        @Nullable
        OrbitMath.Elements orbit;
        /** What a seated pilot is told, from the last judged look, with {@link #last}. */
        @Nullable
        OrbitReadout readout;
        /** What an Orbital Computer aboard is told, from the same judged look as {@link #readout}. */
        @Nullable
        Plot plot;
        /** Its body could not be read at the last look: the next one takes it as just arrived. */
        boolean unread;
        /** Its last look judged nothing: it had just arrived (loaded, found, or come into this black hole's pull) or its body was unread. */
        boolean skipped;
        /** What it was last told, for {@code debug orbit watches}: "came into orbit" or "left orbit (REASON)", and the tick of that look. */
        @Nullable
        String told;
        long toldAt;

        Watched(BlackHoles.Hole hole, OrbitWatch watch) {
            this.hole = hole;
            this.watch = watch;
        }
    }

    /** Vessels a black hole's edge took since the last look ({@link ShipCrossedBlackHoleEvent} not called off), so one gone left as crossed. */
    private static final Set<UUID> CROSSED = new HashSet<>();
    /**
     * Events made while a look walks Sable's list of vessels and the watches, told once it has walked them ({@link #tell}): a listener
     * that removes or makes a vessel, or lets go of a watch, changes neither under it. Server thread only.
     */
    private static final List<Runnable> TOLD = new ArrayList<>();

    private BlackHoleOrbits() {}

    /** {@code ship}'s standing in {@code level} as last judged; empty while no black hole's reach holds it, unloaded, or before its first look. */
    public static Optional<VesselStanding> standing(ServerLevel level, UUID ship) {
        Map<UUID, Watched> watched = WATCHED.get(level);
        Watched one = watched == null ? null : watched.get(ship);
        return one == null ? Optional.empty() : Optional.ofNullable(one.last);
    }

    /**
     * What a seated pilot is told of {@code ship}'s standing in {@code level} ({@link OrbitReadout}): the standing as last judged, with the
     * closest and farthest pass and the lap from that same judged look (not from a look that only noted it, after an unload or an unread
     * body, whose speed is not to be trusted); null while {@link #standing} is empty.
     */
    @Nullable
    public static OrbitReadout readout(ServerLevel level, UUID ship) {
        Map<UUID, Watched> watched = WATCHED.get(level);
        Watched one = watched == null ? null : watched.get(ship);
        return one == null || one.last == null ? null : one.readout;
    }

    /**
     * A vessel's orbit as an Orbital Computer works it out ({@link OrbitPlot}): the black hole it is watched round, and its middle and
     * velocity, all from one judged look.
     */
    public record Plot(OrbitPlot.Hole hole, Vec3 at, Vec3 velocity) {}

    /**
     * What an Orbital Computer aboard {@code ship} in {@code level} is told of its orbit (the Orbital Computer PR 2): from the last judged
     * look, as {@link #readout} is; null while {@link #standing} is empty.
     */
    @Nullable
    public static Plot plot(ServerLevel level, UUID ship) {
        Map<UUID, Watched> watched = WATCHED.get(level);
        Watched one = watched == null ? null : watched.get(ship);
        return one == null || one.last == null ? null : one.plot;
    }

    /**
     * One vessel's watch, for {@code debug orbit}: its standing, the run toward a change ({@link OrbitWatch#progress}), the black hole it
     * is watched round, and whether its last look judged nothing, the vessel having just arrived or its body being unread.
     */
    public record Watch(OrbitWatch.State state, String progress, net.minecraft.resources.ResourceLocation hole, Vec3 centre, boolean lastSkipped) {
    }

    /** {@code ship}'s watch in {@code level}; empty while no black hole's reach holds it, unloaded, or before its first look. Read only. */
    public static Optional<Watch> watch(ServerLevel level, UUID ship) {
        Map<UUID, Watched> watched = WATCHED.get(level);
        Watched one = watched == null ? null : watched.get(ship);
        return one == null ? Optional.empty()
                : Optional.of(new Watch(one.watch.state(), one.watch.progress(), one.hole.kindId(), one.hole.centre(), one.skipped));
    }

    /**
     * One watch of {@code debug orbit watches} (n1129i-debug-orbit-watches), read only: the vessel (its name as its last look saw it), its
     * watch's state and whether it is counted yet ({@link #standing}), the run toward a change, the black hole it is watched round and how
     * far from its centre it was, the server tick of its last look, whether its body was unread then and whether that look judged
     * nothing, what it was last told and when, and whether an edge took it since that look.
     */
    public record WatchRow(UUID ship, @Nullable String name, OrbitWatch.State state, boolean counted, String progress,
            net.minecraft.resources.ResourceLocation hole, Vec3 centre, double distance, long seenAt, boolean unread, boolean skipped,
            @Nullable String told, long toldAt, boolean crossed) {
    }

    /** Every watch in {@code level}, nearest its black hole's centre first. Read only. */
    public static List<WatchRow> watches(ServerLevel level) {
        Map<UUID, Watched> watched = WATCHED.get(level);
        List<WatchRow> rows = new ArrayList<>();
        if (watched != null) {
            watched.forEach((id, one) -> rows.add(new WatchRow(id, one.name, one.watch.state(), one.last != null, one.watch.progress(),
                    one.hole.kindId(), one.hole.centre(), one.orbit == null ? Double.NaN : one.orbit.distance(), one.seenAt, one.unread,
                    one.skipped, one.told, one.toldAt, CROSSED.contains(id))));
        }
        rows.sort(java.util.Comparator.comparingDouble(WatchRow::distance));
        return rows;
    }

    /** The ticks between two looks. */
    public static int lookEvery() {
        return EVERY_TICKS;
    }

    /** How many vessels of {@code level} were seen loaded at the last tick noted. */
    public static int seenLoaded(ServerLevel level) {
        Map<UUID, long[]> present = PRESENT.get(level);
        return present == null ? 0 : present.size();
    }

    /** Lets go of {@code ship}'s watch, as an unload does: its next look is its first, and nothing is said of it until the one after. For GameTests. */
    public static void forget(ServerLevel level, UUID ship) {
        Map<UUID, Watched> watched = WATCHED.get(level);
        Watched one = watched == null ? null : watched.remove(ship);
        if (one != null) {
            letGo(level, ship, one, ShipLeftOrbitEvent.Reason.REMOVED);
            tell();
        }
    }

    /** Told after every other handler: an edge not called off takes the vessel, so one in orbit that is gone at the next look crossed. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipCrossed(ShipCrossedBlackHoleEvent event) {
        if (!event.isCanceled()) {
            CROSSED.add(event.getShip());
        }
    }

    /** As if {@code ship} had been unloaded and loaded again since the last tick: the next look takes it as just arrived. For GameTests. */
    public static void missedATick(ServerLevel level, UUID ship) {
        Map<UUID, long[]> present = PRESENT.get(level);
        long[] seen = present == null ? null : present.get(ship);
        if (seen != null) {
            seen[0] = Long.MIN_VALUE;
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.BLACK_HOLE_ORBITS, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        long tick = event.getServer().getTickCount();
        ServerLevel space = event.getServer().getLevel(ModDimensions.DEEP_SPACE);
        // While the tick is frozen (/tick freeze) nothing moves, so nothing is judged: the first tick after counts as an arrival, so a tick
        // stepped from a freeze (/tick step) is one too, and nothing is judged while stepping.
        if (space == null || !space.tickRateManager().runsNormally()) {
            return;
        }
        present(space, tick);
        if (tick % EVERY_TICKS == 0) {
            look(space, tick);
        }
    }

    /** Notes every vessel loaded in {@code level} this tick, and the tick each was loaded (again) when the last tick did not see it. */
    static void present(ServerLevel level, long tick) {
        Map<UUID, long[]> present = PRESENT.computeIfAbsent(level, l -> new HashMap<>());
        if (!Config.BLACK_HOLES.get()) {
            // Switched off: no standing is said from this tick, not only from the next look, and a vessel in orbit is told as left.
            present.clear();
            Map<UUID, Watched> watched = WATCHED.remove(level);
            if (watched != null) {
                watched.forEach((id, one) -> letGo(level, id, one, ShipLeftOrbitEvent.Reason.REMOVED));
            }
            CROSSED.clear();
            tell();
            return;
        }
        for (var sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (!(sub instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            long[] seen = present.get(ship.getUniqueId());
            if (seen == null) {
                seen = new long[] {tick, tick};
                present.put(ship.getUniqueId(), seen);
            } else if (seen[0] != tick - 1 && seen[0] != tick) {
                seen[1] = tick;
            }
            seen[0] = tick;
        }
        if (tick % EVERY_TICKS == 0) {
            present.values().removeIf(seen -> seen[0] != tick);
        }
    }

    /** One look at every loaded vessel of {@code level}: each one in a black hole's reach is judged and its watch fed. */
    static void look(ServerLevel level, long tick) {
        if (!Config.BLACK_HOLES.get()) {
            Map<UUID, Watched> gone = WATCHED.remove(level);
            if (gone != null) {
                gone.forEach((id, one) -> letGo(level, id, one, ShipLeftOrbitEvent.Reason.REMOVED));
            }
            CROSSED.clear();
            tell();
            return;
        }
        Map<UUID, Watched> watched = WATCHED.computeIfAbsent(level, l -> new HashMap<>());
        Map<UUID, long[]> present = PRESENT.computeIfAbsent(level, l -> new HashMap<>());
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        int leave = Config.BLACK_HOLE_ORBIT_LEAVE_SECONDS.get();
        for (var sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (!(sub instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            Vector3d middle = ship.logicalPose().position();
            Vec3 at = new Vec3(middle.x, middle.y, middle.z);
            BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
            if (hole == null || at.distanceTo(hole.centre()) > hole.reach()) {
                Watched gone = watched.remove(ship.getUniqueId());
                if (gone != null) {
                    letGo(level, ship.getUniqueId(), gone, ShipLeftOrbitEvent.Reason.LEAVES_REACH);
                }
                continue;
            }
            Watched one = watched.get(ship.getUniqueId());
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid()) {
                // No body to read (Sable is still setting it up, or letting it go): its standing is kept, nothing is judged, and the next
                // look takes it as just arrived.
                if (one != null) {
                    one.seenAt = tick;
                    one.unread = true;
                    one.skipped = true;
                }
                continue;
            }
            long[] seen = present.get(ship.getUniqueId());
            boolean other = one != null && one.hole.spot().key() != hole.spot().key();
            boolean arrived = one == null || other || one.seenAt != tick - EVERY_TICKS
                    || seen == null || seen[1] > one.seenAt || one.unread;
            if (other) {
                // Come into another black hole's pull: its orbit round the last one is over.
                letGo(level, ship.getUniqueId(), one, ShipLeftOrbitEvent.Reason.LEAVES_REACH);
            }
            if (one == null || other) {
                one = new Watched(hole, new OrbitWatch(enter, leave));
                watched.put(ship.getUniqueId(), one);
            }
            one.hole = hole;
            Vector3d v = handle.getLinearVelocity(new Vector3d());
            OrbitMath.Elements orbit = OrbitMath.elements(hole.strength(), hole.centre(), at, new Vec3(v.x, v.y, v.z));
            OrbitRules.Verdict verdict = OrbitRules.judge(orbit, hole.innerBand(), hole.reach());
            // In orbit: bound, its closest pass outside the inner band and its farthest inside the reach (n1129d-bh5-reach). Held: its
            // Anchor holds it and paid every stop of the last second in full (n1129d-bh5-held-partial).
            boolean held = AnchorHold.holdsNow(level, ship) && AnchorHold.paidInFull(level, ship);
            OrbitWatch.Sample sample = new OrbitWatch.Sample(verdict.orbits() && !verdict.leavesReach(), orbit.periapsis() < hole.edge(), held, arrived);
            OrbitWatch.Change change = one.watch.feed(sample);
            one.seenAt = tick;
            one.name = ship.getName();
            one.orbit = orbit;
            one.unread = false;
            one.skipped = arrived;
            if (!arrived) {
                // Nothing is said of a vessel before its first judged look: a station loaded held reads as nothing, then held, never as falling.
                one.last = new VesselStanding(standing(one.watch.state()), hole.kindId(), orbit.distance() / hole.edge(), hole.spot().key());
                one.readout = OrbitReadout.of(one.last.standing(), hole.edge(), hole.innerBand(), hole.reach(), orbit);
                one.plot = new Plot(new OrbitPlot.Hole(hole.centre(), hole.strength(), hole.edge(), hole.reach()), at, new Vec3(v.x, v.y, v.z));
            }
            if (change != null) {
                VoidReclaimer.LOGGER.debug("Vessel {} round black hole {}: {} to {}", ship.getUniqueId(), hole.kindId(), change.from(), change.to());
                if (change.to() == OrbitWatch.State.ORBIT) {
                    ShipEnteredOrbitEvent entered = new ShipEnteredOrbitEvent(level, ship.getUniqueId(), one.name, hole.kindId(), hole.centre(), hole.edge(),
                            orbit.periapsis(), orbit.apoapsis(), orbit.period(), orbit.eccentricity());
                    TOLD.add(() -> ShipEvents.ask(entered, "it is in orbit all the same"));
                    one.told = "came into orbit";
                    one.toldAt = tick;
                } else if (change.from() == OrbitWatch.State.ORBIT) {
                    ShipLeftOrbitEvent.Reason reason = change.to() == OrbitWatch.State.HELD ? ShipLeftOrbitEvent.Reason.HELD
                            : OrbitRules.leftReason(orbit.periapsis(), hole.edge(), verdict);
                    post(level, ship.getUniqueId(), one, reason);
                    one.told = "left orbit (" + reason + ")";
                    one.toldAt = tick;
                }
            }
        }
        // Unloaded or removed since the last look: forgotten, and judged again when it is back.
        var it = watched.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (entry.getValue().seenAt != tick) {
                it.remove();
                letGo(level, entry.getKey(), entry.getValue(), CROSSED.contains(entry.getKey()) ? ShipLeftOrbitEvent.Reason.CROSSED : ShipLeftOrbitEvent.Reason.REMOVED);
            }
        }
        CROSSED.clear();
        tell();
    }

    /** Tells the events {@link #TOLD} holds, in the order they were made, and any a listener makes while they are told. */
    private static void tell() {
        while (!TOLD.isEmpty()) {
            List<Runnable> now = new ArrayList<>(TOLD);
            TOLD.clear();
            now.forEach(Runnable::run);
        }
    }

    /** A watch let go of: if it stood in orbit, it is told as left for {@code reason} (at the next {@link #tell}). */
    private static void letGo(ServerLevel level, UUID ship, Watched one, ShipLeftOrbitEvent.Reason reason) {
        if (one.watch.state() == OrbitWatch.State.ORBIT) {
            post(level, ship, one, reason);
        }
    }

    private static void post(ServerLevel level, UUID ship, Watched one, ShipLeftOrbitEvent.Reason reason) {
        OrbitMath.Elements orbit = one.orbit;
        BlackHoles.Hole hole = one.hole;
        ShipLeftOrbitEvent left = new ShipLeftOrbitEvent(level, ship, one.name, hole.kindId(), hole.centre(), hole.edge(), orbit == null ? Double.NaN : orbit.periapsis(),
                orbit == null ? Double.NaN : orbit.apoapsis(), orbit == null ? Double.NaN : orbit.period(), orbit == null ? Double.NaN : orbit.eccentricity(), reason);
        TOLD.add(() -> ShipEvents.ask(left, "it has left its orbit all the same"));
    }

    private static VesselStanding.Standing standing(OrbitWatch.State state) {
        return switch (state) {
            case NONE -> VesselStanding.Standing.NONE;
            case ORBIT -> VesselStanding.Standing.ORBIT;
            case HELD -> VesselStanding.Standing.HELD;
        };
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        // A stop tells nothing: the orbits are not over, only not watched.
        WATCHED.clear();
        CROSSED.clear();
        PRESENT.clear();
        TOLD.clear();
    }
}
