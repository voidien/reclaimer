package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitRules;
import com.voidreclaimer.space.OrbitWatch;
import com.voidreclaimer.station.AnchorHold;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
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
 * live speed when it is back (n1129d-bh5-save-state). {@link VesselStanding} is the read side.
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
        final long hole;
        final OrbitWatch watch;
        VesselStanding last;
        long seenAt;
        /** Its body could not be read at the last look: the next one takes it as just arrived. */
        boolean unread;

        Watched(long hole, OrbitWatch watch) {
            this.hole = hole;
            this.watch = watch;
        }
    }

    private BlackHoleOrbits() {}

    /** {@code ship}'s standing in {@code level} as last judged; empty while no black hole's reach holds it, unloaded, or before its first look. */
    public static Optional<VesselStanding> standing(ServerLevel level, UUID ship) {
        Map<UUID, Watched> watched = WATCHED.get(level);
        Watched one = watched == null ? null : watched.get(ship);
        return one == null ? Optional.empty() : Optional.ofNullable(one.last);
    }

    /** Lets go of {@code ship}'s watch, as an unload does: its next look is its first, and nothing is said of it until the one after. For GameTests. */
    public static void forget(ServerLevel level, UUID ship) {
        Map<UUID, Watched> watched = WATCHED.get(level);
        if (watched != null) {
            watched.remove(ship);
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
            // Switched off: no standing is said from this tick, not only from the next look.
            present.clear();
            WATCHED.remove(level);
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
        Map<UUID, Watched> watched = WATCHED.computeIfAbsent(level, l -> new HashMap<>());
        Map<UUID, long[]> present = PRESENT.computeIfAbsent(level, l -> new HashMap<>());
        if (!Config.BLACK_HOLES.get()) {
            watched.clear();
            return;
        }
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
                watched.remove(ship.getUniqueId());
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
                }
                continue;
            }
            long[] seen = present.get(ship.getUniqueId());
            boolean arrived = one == null || one.hole != hole.spot().key() || one.seenAt != tick - EVERY_TICKS
                    || seen == null || seen[1] > one.seenAt || one.unread;
            if (one == null || one.hole != hole.spot().key()) {
                one = new Watched(hole.spot().key(), new OrbitWatch(enter, leave));
                watched.put(ship.getUniqueId(), one);
            }
            Vector3d v = handle.getLinearVelocity(new Vector3d());
            OrbitMath.Elements orbit = OrbitMath.elements(hole.strength(), hole.centre(), at, new Vec3(v.x, v.y, v.z));
            OrbitRules.Verdict verdict = OrbitRules.judge(orbit, hole.innerBand(), hole.reach());
            // In orbit: bound, its closest pass outside the inner band and its farthest inside the reach (n1129d-bh5-reach). Held: its
            // Anchor holds it and paid every stop of the last second in full (n1129d-bh5-held-partial).
            boolean held = AnchorHold.holdsNow(level, ship) && AnchorHold.paidInFull(level, ship);
            OrbitWatch.Sample sample = new OrbitWatch.Sample(verdict.orbits() && !verdict.leavesReach(), orbit.periapsis() < hole.edge(), held, arrived);
            OrbitWatch.Change change = one.watch.feed(sample);
            one.seenAt = tick;
            one.unread = false;
            if (!arrived) {
                // Nothing is said of a vessel before its first judged look: a station loaded held reads as nothing, then held, never as falling.
                one.last = new VesselStanding(standing(one.watch.state()), hole.kindId(), orbit.distance() / hole.edge());
            }
            if (change != null) {
                VoidReclaimer.LOGGER.debug("Vessel {} round black hole {}: {} to {}", ship.getUniqueId(), hole.kindId(), change.from(), change.to());
            }
        }
        // Unloaded or removed since the last look: forgotten, and judged again when it is back.
        watched.values().removeIf(one -> one.seenAt != tick);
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
        WATCHED.clear();
        PRESENT.clear();
    }
}
