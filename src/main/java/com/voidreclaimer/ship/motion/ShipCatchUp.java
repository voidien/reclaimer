package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipCaughtUpEvent;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.CatchUpTides;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.debug.DebugAttractor;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.ShipCrash;
import com.voidreclaimer.ship.jump.JoinedHulls;
import com.voidreclaimer.ship.jump.JumpClear;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitPath;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.SavedHold;
import com.voidreclaimer.station.AnchorHold;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * The orbit catch-up's wake (black holes Phase 5, the owner's answers {@code n1129d-bh5-catch-up}, {@code n1129j-*} and
 * {@code n1129k-wake-*}): a vessel back after time away in a black hole's reach is moved on along its orbit by the time it was away, as
 * if it had flown on loaded, up to {@code ships.catchUpMaxTicks}. On by default since the whole catch-up was built ({@code ships.catchUpOrbits}).
 *
 * <p>As it wakes ({@link ShipResume#arrive}, once its speeds are back) a vessel goes on a list, behind by its time away, capped; while it
 * is behind, its remembered row is stamped that much earlier ({@link #stamp}), so one unloaded again before it caught up still owes the
 * whole time. At the end of each tick, ahead of the edge ({@code BlackHoleShips} at HIGH), each one behind is planned again from where it
 * is now plus that fixed time ({@link ShipCatchUpRules#verdict}): one the rules keep where it woke leaves the list. One that goes waits,
 * up to {@code ships.catchUpWaitTicks}, for its landing to be loaded and ticking (a ticket holds it), the entities in and round its hull
 * to be loaded, and the bodies waiting to be held in it again to be held; then it is moved there, turned as it was, at the orbit's speed
 * there, with every loose thing in its hull ({@link Jumps#carryLoose}), each given the hull's change of speed, and what would read the move as
 * motion forgets it (the crash check, the edge, the G-force meter).
 *
 * <p>A vessel that stays on its orbit, leaves the black hole's reach or meets a limit on the way lands where its path ends; one whose path
 * crosses the edge is taken by it ({@link #lost}); one whose path dips into the inner band is moved, then torn as its passes would have
 * torn it ({@link CatchUpTides}); one that would land against something is moved only as far as its path is clear, short of it by the gap,
 * and meets it live, as a crash ({@link CatchUpCrash}; buried, it stays where it woke). Server thread.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipCatchUp {
    /**
     * A vessel woken behind: the ticks it owes (its time away, capped), the game tick it woke, what its row said, and whether the rules
     * have let it go (only then is its row stamped earlier: one the rules keep where it woke owes nothing), and its hull's middle as it woke,
     * from which an armed guest keeps their place (rejoin-dampener-frame), its turn as it woke, which an armed guest's place is turned with
     * (carried-frame-turn).
     */
    record Behind(long lag, long woke, ShipCatchUpRules.Row row, boolean going, Vec3 wokeAt, Quaterniondc wokeTurn) {
        /** The same, let go by the rules. */
        Behind letGo() {
            return new Behind(lag, woke, row, true, wokeAt, wokeTurn);
        }
    }

    /** How a vessel behind fared this tick: still waiting, or done (moved, or left where it woke). */
    enum Step {
        WAIT, DONE
    }

    /** What became of a vessel's catch-up: the fate it was moved by, or why it stays; for a readout and the tests. */
    public record Outcome(Optional<OrbitPath.Fate> moved, Optional<ShipCatchUpRules.Reason> stayed, String why, long tick) {}

    private static final Map<ServerLevel, Map<UUID, Behind>> BEHIND = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Map<UUID, Outcome>> LAST = Collections.synchronizedMap(new WeakHashMap<>());
    /** Holds a vessel's live place and its landing loaded while it waits, and the landing as it settles there. */
    private static final TicketType<ChunkPos> LANDING = TicketType.create("void_reclaimer_catch_up", Comparator.comparingLong(ChunkPos::toLong), 100);
    /** Holds where a vessel handed back short of what it lands against meets it, live (n1129k-wake-crash-gap: up to 200 ticks). */
    private static final TicketType<ChunkPos> CRASH = TicketType.create("void_reclaimer_catch_up_crash", Comparator.comparingLong(ChunkPos::toLong), 200);
    /** Blocks round a crash's hand-back and its blocked landing held loaded as it meets what it lands against. */
    static final double CRASH_MARGIN = 16.0;
    /** Blocks round a hull whose entities must be loaded before it moves: what rides it or stands near it goes with it or stays, whole. */
    static final double ENTITY_MARGIN = 32.0;
    /** The most chunks each way round a live place or a landing held loaded: a hull wider than that waits, then wakes where it was. */
    static final int MOST_CHUNKS = 8;

    private ShipCatchUp() {}

    /**
     * {@code ship} woke in {@code level} with its remembered {@code row}: back where the row was taken ({@code samePlace}) and with its
     * resume not cancelled by an addon ({@code cancelled}). With the catch-up on and time owed, it goes on the list. From the step's start,
     * after its speeds are back.
     */
    static void woke(ServerLevel level, ServerSubLevel ship, ShipSpeeds.Speeds row, boolean samePlace, boolean cancelled) {
        if (!Config.SHIP_CATCH_UP_ORBITS.get()) {
            return;
        }
        long now = level.getGameTime();
        long away = ShipSpeeds.awayTicks(row, now);
        long cap = Config.SHIP_CATCH_UP_MAX_TICKS.get();
        if (away <= 0 || cap <= 0) {
            return;
        }
        BEHIND.computeIfAbsent(level, key -> Collections.synchronizedMap(new HashMap<>()))
                .put(ship.getUniqueId(), new Behind(Math.min(away, cap), now, new ShipCatchUpRules.Row(row.stamped(), samePlace, cancelled), false, middle(ship),
                        new Quaterniond(ship.logicalPose().orientation())));
    }

    /**
     * For a GameTest: {@code ship} in {@code level}, loaded, wakes as if back now after {@code awayTicks} away, where its row was taken,
     * its resume {@code cancelled} by an addon or not; the next ticks catch it up as they would a vessel back from an unload.
     */
    public static void wokeAfter(ServerLevel level, ServerSubLevel ship, long awayTicks, boolean cancelled) {
        Vec3 at = middle(ship);
        ShipSpeeds.Speeds row = new ShipSpeeds.Speeds(0, 0, 0, 0, 0, 0, at.x, at.y, at.z, level.getGameTime() - awayTicks - 1);
        woke(level, ship, row, true, cancelled);
    }

    /** The game tick {@code ship}'s row is stamped with now: {@code now}, or as much earlier as it is behind (read by the GameTests too). */
    public static long stamp(ServerLevel level, UUID ship, long now) {
        Map<UUID, Behind> behind = BEHIND.get(level);
        Behind one = behind == null ? null : behind.get(ship);
        return one == null || !one.going() ? now : now - one.lag();
    }

    /** Whether {@code ship} is behind in {@code level}: woken and not caught up yet. */
    public static boolean behind(ServerLevel level, UUID ship) {
        Map<UUID, Behind> behind = BEHIND.get(level);
        return behind != null && behind.containsKey(ship);
    }

    /** What became of {@code ship}'s last catch-up in {@code level}, if it had one this session. */
    public static Optional<Outcome> last(ServerLevel level, UUID ship) {
        Map<UUID, Outcome> last = LAST.get(level);
        return Optional.ofNullable(last == null ? null : last.get(ship));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            Map<UUID, Behind> behind = BEHIND.get(level);
            if (behind == null || behind.isEmpty()) {
                continue;
            }
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            for (UUID id : List.copyOf(behind.keySet())) {
                Behind one = behind.get(id);
                SubLevel found = container == null ? null : container.getSubLevel(id);
                if (one == null || !(found instanceof ServerSubLevel ship) || ship.isRemoved()) {
                    behind.remove(id);
                    continue;
                }
                Step step;
                try {
                    step = step(level, ship, one);
                } catch (RuntimeException e) {
                    VoidReclaimer.LOGGER.error("The catch-up of vessel {} failed; it stays where it woke", id, e);
                    step = Step.DONE;
                }
                if (step == Step.DONE) {
                    behind.remove(id);
                }
            }
        }
    }

    private static Step step(ServerLevel level, ServerSubLevel ship, Behind one) {
        Vec3 middle = middle(ship);
        long now = level.getGameTime();
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle == null || !handle.isValid() || ship.getMassTracker() == null) {
            // Its body is not ready to be read or moved yet: a velocity read now would plan a fall.
            return now - one.woke() < Config.SHIP_CATCH_UP_WAIT_TICKS.get() ? Step.WAIT
                    : stayed(level, ship, ShipCatchUpRules.Reason.NOT_READY, "its body was never ready", now);
        }
        if (now - one.woke() < Config.SHIP_CATCH_UP_WAIT_TICKS.get() && crewUnsettled(level, ship.getUniqueId())) {
            // An armed guest whose client has not yet confirmed where it is, as one still loading the world after their login, would take
            // the carry's teleport late: the server sends it again 20 ticks on, absolute, which zeroes the kick taken before it, and the guest
            // is left at rest (bh5-kick-resend). Wait for them, as for the body; past the wait, go on with them as they are.
            return Step.WAIT;
        }
        BlackHoles.Hole hole = BlackHolePull.nearest(level, middle.x, middle.z);
        Vector3d v = handle.getLinearVelocity(new Vector3d());
        OrbitMath.Flight start = new OrbitMath.Flight(middle, new Vec3(v.x, v.y, v.z));
        OrbitPath.Path path = null;
        OrbitPath.Hole view = null;
        double lap = Double.POSITIVE_INFINITY;
        boolean inReach = false;
        double seconds = ShipCatchUpRules.seconds(one.lag(), Config.SHIP_CATCH_UP_MAX_TICKS.get());
        if (hole != null && seconds > 0) {
            view = new OrbitPath.Hole(hole.centre(), hole.strength(), hole.edge(), hole.innerBand(), hole.reach());
            double inset = inset(ship, middle);
            // The level's height, its hull's reach above and below its middle and a block in: a path that meets the top or the bottom
            // stops there (n1129k-wake-clipped) with its whole hull inside, which JumpClear needs of a landing (finding 8: it was refused),
            // its reach read from the box it has now (box), not Sable's of a tick ago.
            AABB hull = box(ship);
            OrbitPath.Limits height = new OrbitPath.Limits(level.getMinBuildHeight() + (middle.y - hull.minY) + 1,
                    level.getMaxBuildHeight() - (hull.maxY - middle.y) - 1, List.of());
            path = OrbitPath.walk(view, start, seconds, height, inset);
            // Another black hole's reach on the way stops it there, CLIPPED, to fly on loaded (the owner, 2026-11-29: "stops at the other's edge").
            List<OrbitPath.Ball> others = otherReaches(level, hole, path.end().at());
            if (!others.isEmpty()) {
                path = OrbitPath.walk(view, start, seconds, new OrbitPath.Limits(height.minY(), height.maxY(), others), inset);
            }
            inReach = middle.distanceTo(hole.centre()) <= hole.reach();
            OrbitMath.Elements orbit = OrbitMath.elements(hole.strength(), hole.centre(), middle, start.velocity());
            lap = orbit.bound() && orbit.period() > 0 ? orbit.period() : Double.POSITIVE_INFINITY;
        }
        boolean dragOn = Config.SHIP_CLOUD_DRAG.get() > 0.0 && Config.CLOUD_DRAG.get() > 0.0;
        DustField field = dragOn ? DustField.of(level) : null;
        OrbitPath.Hole planned = view;
        OrbitPath.Path walked = path;
        ShipCatchUpRules.Flags flags = new ShipCatchUpRules.Flags(Config.SHIP_CATCH_UP_ORBITS.get(), DebugAttractor.of(level) != null,
                AnchorHold.holdsNow(level, ship), joined(level, ship),
                touching(level, ship),
                com.voidreclaimer.ship.HelmBlockEntity.parkedAboard(level, ship));
        ShipCatchUpRules.Verdict verdict = ShipCatchUpRules.verdict(one.row(), one.lag(), Config.SHIP_CATCH_UP_MAX_TICKS.get(), flags, path, inReach,
                lap, t -> field != null && planned != null && walked != null
                        && field.sample(OrbitPath.at(planned, start, walked, t)).density() > 0.0,
                dragOn);
        if (verdict instanceof ShipCatchUpRules.Stay stay) {
            return stayed(level, ship, stay.reason(), "the rules: " + stay.reason(), now);
        }
        OrbitPath.Path go = ((ShipCatchUpRules.Go) verdict).path();
        if (go.fate() == OrbitPath.Fate.LOST) {
            return lost(level, ship, one, hole, middle, go, now);
        }
        AABB box = box(ship);
        Vec3 to = go.end().at();
        AABB landing = box.move(to.subtract(middle));
        // Its live place and its landing are held loaded while it waits: a vessel on its orbit goes on flying meanwhile.
        hold(level, box.inflate(ENTITY_MARGIN));
        hold(level, landing.inflate(ENTITY_MARGIN));
        if (!one.going()) {
            Map<UUID, Behind> list = BEHIND.get(level);
            if (list != null) {
                list.put(ship.getUniqueId(), one.letGo());
            }
        }
        if (!ready(level, ship, box, landing)) {
            if (now - one.woke() < Config.SHIP_CATCH_UP_WAIT_TICKS.get()) {
                return Step.WAIT;
            }
            return stayed(level, ship, ShipCatchUpRules.Reason.NOT_READY, "its landing or the things round it never loaded", now);
        }
        OrbitMath.Flight end = go.end();
        double endsAt = go.endsAt();
        String crash = "";
        AABB crashArea = null;
        if (!JumpClear.clear(level, ship, landing)) {
            // A landing against something is met as a crash: the vessel goes as far as its path is clear, short of what it lands against
            // by the gap, and meets the rest live (n1129k-wake-crash-gap, n1129k-wake-rock-laps, n1129k-wake-buried).
            CatchUpCrash.Plan plan = CatchUpCrash.plan(t -> OrbitPath.flight(planned, start, go, t), go.endsAt(),
                    at -> chunksLoaded(level, box.move(at.subtract(middle))), at -> JumpClear.clear(level, ship, box.move(at.subtract(middle))));
            if (plan instanceof CatchUpCrash.Unloaded unloaded) {
                hold(level, box.move(unloaded.at().subtract(middle)).inflate(ENTITY_MARGIN));
                return now - one.woke() < Config.SHIP_CATCH_UP_WAIT_TICKS.get() ? Step.WAIT
                        : stayed(level, ship, ShipCatchUpRules.Reason.NOT_READY, "the path back from its blocked landing never loaded", now);
            }
            if (plan instanceof CatchUpCrash.Buried) {
                return stayed(level, ship, ShipCatchUpRules.Reason.BURIED, String.format(java.util.Locale.ROOT,
                        "its landing is buried: no clear place on the last %.0f blocks of its path", CatchUpCrash.SEARCH_BLOCKS), now);
            }
            CatchUpCrash.HandBack back = (CatchUpCrash.HandBack) plan;
            if (back.t() <= 0) {
                return stayed(level, ship, null, String.format(java.util.Locale.ROOT,
                        "what it would land against lies %.1f blocks on, nearer than the gap: it meets it live from where it woke", back.gap()), now);
            }
            AABB blocked = landing;
            end = OrbitPath.flight(planned, start, go, back.t());
            endsAt = back.t();
            to = end.at();
            landing = box.move(to.subtract(middle));
            hold(level, landing.inflate(ENTITY_MARGIN));
            if (!ready(level, ship, box, landing)) {
                return now - one.woke() < Config.SHIP_CATCH_UP_WAIT_TICKS.get() ? Step.WAIT
                        : stayed(level, ship, ShipCatchUpRules.Reason.NOT_READY, "the place short of its blocked landing never loaded", now);
            }
            crashArea = landing.minmax(blocked);
            crash = String.format(java.util.Locale.ROOT, ", handed back %.1f blocks short of what it lands against", back.gap());
        }
        // The last word is an addon's or a CC script's: cancelled, it stays where it woke (the owner, n1129l-wake-event).
        if (NeoForge.EVENT_BUS.post(new ShipCaughtUpEvent(level, ship.getUniqueId(), middle, to, endsAt)).isCanceled()) {
            return stayed(level, ship, ShipCatchUpRules.Reason.CANCELLED, "an addon cancelled the catch-up (ShipCaughtUpEvent)", now);
        }
        move(level, ship, box, middle, one, new Vec3(v.x, v.y, v.z), end);
        if (crashArea != null) {
            // Held while it meets what it lands against, live (n1129k-wake-crash-gap: up to 200 ticks).
            hold(level, CRASH, crashArea.inflate(CRASH_MARGIN));
        }
        List<OrbitPath.Window> windows = upTo(go.bandWindows(), endsAt);
        double inBand = windows.stream().mapToDouble(OrbitPath.Window::seconds).sum();
        if (inBand > 0) {
            // Its passes through the inner band tear it as they would have, now it is where they led (n1129j-catchup-unsafe).
            CatchUpTides.start(level, ship, hole, t -> OrbitPath.at(planned, start, go, t), windows);
        }
        LAST.computeIfAbsent(level, key -> Collections.synchronizedMap(new HashMap<>()))
                .put(ship.getUniqueId(), new Outcome(Optional.of(go.fate()), Optional.empty(), String.format(java.util.Locale.ROOT,
                        "%s after %.1f s, %.0f blocks on%s%s", go.fate(), endsAt, to.distanceTo(middle),
                        inBand > 0 ? String.format(java.util.Locale.ROOT, ", %.1f s of it in the inner band", inBand) : "", crash), now));
        VoidReclaimer.LOGGER.info("The vessel {} ({}) caught up {} s away: {} at {}{}", ship.getName(), ship.getUniqueId(),
                String.format(java.util.Locale.ROOT, "%.1f", seconds), go.fate(), to, crash);
        return Step.DONE;
    }

    /**
     * A vessel whose path crossed its black hole's edge while it was away is taken by it now, as a live crossing takes one, with its crew
     * and all aboard ({@link BlackHoleShips#takeNow}; the inner band on the way is the edge's too, so no tides first). Its hull and what
     * is round it are held loaded and waited for, as a landing is, so that nothing aboard is left behind. An addon may first keep it where
     * it woke ({@link ShipCaughtUpEvent}, its {@code to} where it crossed), then spare it from the edge as it may a live crossing
     * ({@code ShipCrossedBlackHoleEvent}; n1129k-wake-spared): then it stays where it woke, for SPARED.
     */
    private static Step lost(ServerLevel level, ServerSubLevel ship, Behind one, BlackHoles.Hole hole, Vec3 middle, OrbitPath.Path go, long now) {
        AABB box = box(ship);
        hold(level, box.inflate(ENTITY_MARGIN));
        if (!one.going()) {
            Map<UUID, Behind> list = BEHIND.get(level);
            if (list != null) {
                list.put(ship.getUniqueId(), one.letGo());
            }
        }
        if (!ready(level, ship, box, box)) {
            if (now - one.woke() < Config.SHIP_CATCH_UP_WAIT_TICKS.get()) {
                return Step.WAIT;
            }
            return stayed(level, ship, ShipCatchUpRules.Reason.NOT_READY, "what is round it never loaded", now);
        }
        Vec3 crossed = go.end().at();
        if (NeoForge.EVENT_BUS.post(new ShipCaughtUpEvent(level, ship.getUniqueId(), middle, crossed, go.endsAt())).isCanceled()) {
            return stayed(level, ship, ShipCatchUpRules.Reason.CANCELLED, "an addon cancelled the catch-up (ShipCaughtUpEvent)", now);
        }
        UUID id = ship.getUniqueId();
        String name = ship.getName();
        if (!BlackHoleShips.takeNow(ship, hole)) {
            return stayed(level, ship, ShipCatchUpRules.Reason.SPARED, "an addon spared it from the edge (ShipCrossedBlackHoleEvent)", now);
        }
        LAST.computeIfAbsent(level, key -> Collections.synchronizedMap(new HashMap<>()))
                .put(id, new Outcome(Optional.of(OrbitPath.Fate.LOST), Optional.empty(), String.format(java.util.Locale.ROOT,
                        "taken by the edge %.1f s on", go.endsAt()), now));
        VoidReclaimer.LOGGER.info("The vessel {} ({}) crossed the edge of the {} {} s into its time away, and is taken", name, id, hole.kindId(),
                String.format(java.util.Locale.ROOT, "%.1f", go.endsAt()));
        return Step.DONE;
    }

    /** Whether the vessel {@code ship} has woken behind in {@code level} and not been caught up yet: on the list a catch-up plans from. */
    public static boolean isBehind(ServerLevel level, UUID ship) {
        Map<UUID, Behind> list = BEHIND.get(level);
        return list != null && list.containsKey(ship);
    }

    /**
     * The reaches of the other black holes a path from {@code hole} to {@code to} could meet: those of the regions round the line from
     * the hole's middle to {@code to}, where the path ends with only the level's height for a limit. That takes in the hole's own
     * neighbours, whose reaches its conic could touch, and the strip its straight tail crosses once out of the reach. A region is far
     * wider than a reach (20,000 blocks against 1,280 for a large hole), so the regions either side of the line hold every reach it can
     * meet. Public for the GameTests, which plan the same path.
     */
    public static List<OrbitPath.Ball> otherReaches(ServerLevel level, BlackHoles.Hole hole, Vec3 to) {
        BlackHoleField field = BlackHoles.fieldOf(level);
        if (field == null) {
            return List.of();
        }
        List<OrbitPath.Ball> balls = new java.util.ArrayList<>();
        for (BlackHoleField.Spot spot : field.along(hole.centre(), to)) {
            if (spot.key() == hole.spot().key()) {
                continue;
            }
            BlackHoles.Hole other = BlackHoles.of(level, spot);
            if (other != null) {
                balls.add(new OrbitPath.Ball(other.centre(), other.reach()));
            }
        }
        return balls;
    }

    private static Step stayed(ServerLevel level, ServerSubLevel ship, ShipCatchUpRules.Reason reason, String why, long now) {
        LAST.computeIfAbsent(level, key -> Collections.synchronizedMap(new HashMap<>()))
                .put(ship.getUniqueId(), new Outcome(Optional.empty(), Optional.ofNullable(reason), why, now));
        VoidReclaimer.LOGGER.debug("The vessel {} stays where it woke: {}", ship.getUniqueId(), why);
        return Step.DONE;
    }

    /**
     * Whether {@code ship} may move now: the entities in and round its hull and round its landing are loaded, its landing's blocks tick,
     * and no body saved in its frame still waits to be held in it again.
     */
    private static boolean ready(ServerLevel level, ServerSubLevel ship, AABB box, AABB landing) {
        if (!entitiesLoaded(level, box.inflate(ENTITY_MARGIN)) || !entitiesLoaded(level, landing.inflate(ENTITY_MARGIN))) {
            return false;
        }
        if (!JumpClear.ticking(level, landing)) {
            return false;
        }
        for (Entity waiting : Holds.waiting(level).keySet()) {
            SavedHold saved = waiting.getExistingDataOrNull(ModAttachments.SAVED_HOLD);
            if (saved != null && ship.getUniqueId().equals(saved.ship())) {
                return false;
            }
        }
        return true;
    }

    /** Whether every chunk under {@code box} is loaded now, so its blocks can be read without waiting on a load. */
    private static boolean chunksLoaded(ServerLevel level, AABB box) {
        int x0 = Mth.floor(box.minX) >> 4, x1 = Mth.floor(box.maxX) >> 4, z0 = Mth.floor(box.minZ) >> 4, z1 = Mth.floor(box.maxZ) >> 4;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The spans of {@code windows} before second {@code until}: a crash's hand-back cuts the passes it would have made after it. */
    static List<OrbitPath.Window> upTo(List<OrbitPath.Window> windows, double until) {
        List<OrbitPath.Window> cut = new java.util.ArrayList<>();
        for (OrbitPath.Window window : windows) {
            if (window.from() < until) {
                cut.add(new OrbitPath.Window(window.from(), Math.min(window.to(), until)));
            }
        }
        return cut;
    }

    private static boolean entitiesLoaded(ServerLevel level, AABB box) {
        int x0 = Mth.floor(box.minX) >> 4, x1 = Mth.floor(box.maxX) >> 4, z0 = Mth.floor(box.minZ) >> 4, z1 = Mth.floor(box.maxZ) >> 4;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!level.areEntitiesLoaded(ChunkPos.asLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Holds every chunk {@code area} touches loaded, with its entities (a region ticket round its middle, at most {@link #MOST_CHUNKS} out). */
    private static void hold(ServerLevel level, AABB area) {
        hold(level, LANDING, area);
    }

    /** As {@link #hold(ServerLevel, AABB)}, with a ticket of {@code type}, which lets go of the area as its own lifetime says. */
    private static void hold(ServerLevel level, TicketType<ChunkPos> type, AABB area) {
        int x0 = Mth.floor(area.minX) >> 4, x1 = Mth.floor(area.maxX) >> 4, z0 = Mth.floor(area.minZ) >> 4, z1 = Mth.floor(area.maxZ) >> 4;
        ChunkPos middle = new ChunkPos((x0 + x1) >> 1, (z0 + z1) >> 1);
        int out = Math.max(Math.max(middle.x - x0, x1 - middle.x), Math.max(middle.z - z0, z1 - middle.z)) + 1;
        int radius = Math.min(out, MOST_CHUNKS);
        level.getChunkSource().addRegionTicket(type, middle, radius, middle);
        // Written down until it lapses, so a GameTest batch can let go of the batch before's (letGoOfHolds).
        long now = level.getGameTime();
        Map<Held, Long> held = HELD.computeIfAbsent(level, l -> new java.util.LinkedHashMap<>());
        held.values().removeIf(until -> until < now);
        held.put(new Held(type, middle, radius), now + type.timeout());
    }

    /** A region ticket {@link #hold} added: its type, its middle (also its value) and how far out it reaches. */
    private record Held(TicketType<ChunkPos> type, ChunkPos middle, int radius) {}

    /** Each level's tickets {@link #hold} added that may still stand, with the game time each lapses. Server thread only. */
    private static final Map<ServerLevel, Map<Held, Long>> HELD = new WeakHashMap<>();

    /**
     * Takes away every ticket {@link #hold} added in {@code level} that still stands. Test infrastructure only
     * ({@code GameTestBatchChunkMixin}, as a batch starts): a landing a test waits on to load was found loaded already by the batch
     * before's landing ticket, which stands {@link #LANDING}'s 100 ticks, and the catch-up never waited (catchup-batch-tickets).
     */
    public static void letGoOfHolds(ServerLevel level) {
        Map<Held, Long> held = HELD.remove(level);
        if (held != null) {
            for (Held one : held.keySet()) {
                level.getChunkSource().removeRegionTicket(one.type(), one.middle(), one.radius(), one.middle());
            }
        }
    }

    /**
     * Moves {@code ship}, whose hull's box is {@code box}, middle {@code from} and speed {@code speed}, to {@code end}: its middle there,
     * turned as it was, at the orbit's speed there, its spin kept, with every loose thing in the box and its armed crew wherever they stand,
     * each given the hull's change of speed so it keeps its speed relative to the hull (a player on their client, {@link Jumps#carry}; an
     * armed guest the hull's speed less their own, {@link #guestKick}); what
     * reads its motion forgets the move as soon as it is made, but for {@code ShipMotion}'s 20-tick average (known issue
     * ship-move-frame-spike). The orbit watch is left alone: its next look judges the vessel at its true
     * speed on the same orbit, and forgetting it would tell addons it was removed.
     */
    private static void move(ServerLevel level, ServerSubLevel ship, AABB box, Vec3 from, Behind woke, Vec3 speed, OrbitMath.Flight end) {
        Vec3 to = end.at();
        UUID id = ship.getUniqueId();
        // What rides the hull stands on its faces, not in its blocks: a flat deck's box ends at its top face, where a player's feet and an
        // item resting on it begin, and AABB.intersects is strict. The meter gets the same box, or a rider carried reads the move as G.
        AABB carry = Jumps.riders(box);
        // A player is carried only riding the vessel (Sable tracks them to it): one flying through its hangar as it moves is not taken
        // hundreds of blocks, as a jump is a pilot's choice and a catch-up is not (the owner, n1129l-wake-fly-through, 2026-11-29). One
        // back from a logout aboard it and armed for it (a pilot whose seat went with the unload) is its crew, as the edge counts them,
        // and goes with it wherever they stand, keeping their place to it, as the edge takes them wherever they stand (the owner,
        // n1129o-wake-armed-guest, 2026-11-30), but for one riding something or held to a frame, whom moving alone would break from
        // the ride or the hold (a default taken alone, n1130w-armed-guest-held).
        List<ServerPlayer> crew = CrewAway.armedFor(level, id);
        List<Entity> riders = new ArrayList<>(Jumps.looseIn(level, ship, carry,
                entity -> !(entity instanceof Player) || Jumps.aboard(entity, ship) || crew.contains(entity)));
        for (ServerPlayer guest : crew) {
            if (!riders.contains(guest) && Jumps.movable(guest)) {
                riders.add(guest);
            }
        }
        // Each is given the hull's change of speed, to add to the speed they had with it; but an armed guest came back to a client at rest,
        // holding none of the hull's speed, and is given the hull's speed now less what they have made since the login (their motion as
        // the server sees it), so they go on with the hull rather than drift off it at its speed before (bh5-rejoin-kick: in solo 12-12b's
        // LAN look a guest so carried round a black hole fell in 4 s later).
        Vec3 change = end.velocity().subtract(speed);
        // An armed guest keeps their place to the hull as it woke, not as it is now: they came back at rest and stayed there while it flew on
        // through the wait for their client (kick-resend), about 24 blocks in solo 12-12c's LAN look (rejoin-dampener-frame). Their place is
        // in the hull's own coordinates, turned with it by the spin it kept through the wait (carried-frame-turn); it lands turned as it is
        // now. (A jump in the wait that carried them moved them past Holds.MOST_MOVE, which disarms them: they are no crew by then.)
        Vec3 by = to.subtract(from);
        Quaterniondc turnNow = new Quaterniond(ship.logicalPose().orientation());
        // A pilot whose seat went with the unload was left at the seat's spot, inside the Helm's chair: they are set where a pilot getting
        // up is, on its base, as their client's copy of the moving hull would shove them out of it, zeroing their speed with the deck on an
        // axis, and the tide flung them off it (rejoin-drift-cause, the third cause).
        // A guest whose line holds their place on the hull as they logged out (one hovering in its frame) is carried to that place: the
        // hull flew on between the logout and its unload, so where they came back lay off it as it woke (12 blocks in rejoin-disarm's look,
        // where the guest then crossed the edge a second after the carry). Their place is in the hull's own coordinates either way.
        java.util.Map<ServerPlayer, Vec3> placeAtWake = new java.util.HashMap<>();
        java.util.Map<ServerPlayer, Vec3> placeKept = new java.util.HashMap<>();
        Set<ServerPlayer> fromLine = new HashSet<>();
        Vec3 rotationPoint = new Vec3(ship.logicalPose().rotationPoint().x(), ship.logicalPose().rotationPoint().y(), ship.logicalPose().rotationPoint().z());
        for (ServerPlayer guest : crew) {
            Optional<Vec3> left = CrewAway.placeOn(guest, id);
            left.ifPresent(plot -> fromLine.add(guest));
            Vec3 place = left.map(plot -> plot.subtract(rotationPoint)).orElseGet(() -> ShipKinematics.inHull(guest.position(), woke.wokeAt(), woke.wokeTurn()));
            placeAtWake.put(guest, place);
            // Only a rider is carried to its kept place: a guest still seated goes with the seat, and is never set off the chair.
            Vec3 feet = place.add(rotationPoint);
            Vec3 clear = riders.contains(guest) ? com.voidreclaimer.ship.HelmSeat.offChair(level, feet, guest) : feet;
            placeKept.put(guest, clear == feet ? place : clear.subtract(rotationPoint));
        }
        Jumps.carry(riders, rider -> rider instanceof ServerPlayer guest && crew.contains(guest)
                ? ShipKinematics.atHull(placeKept.get(guest), to, turnNow).subtract(guest.position()) : by,
                rider -> rider instanceof ServerPlayer guest && crew.contains(guest)
                ? guestKick(end.velocity(), guest.getData(ModAttachments.FLIGHT_TRACKER).motion()) : change,
                rider -> rider instanceof ServerPlayer guest && crew.contains(guest) ? new com.voidreclaimer.network.AddSpeedPayload.Frame(id, to, end.velocity().scale(1 / 20.0)) : null, () -> {
            GForceMeter.carried(level, carry);
            RigidBodyHandle.of(ship).teleport(new Vector3d(to.x, to.y, to.z), new Quaterniond(turnNow));
            ShipCrash.forget(id);
            BlackHoleShips.moved(id, to);
            ShipG.reset(ship);
        });
        // Their server-side frame too, as their client takes it with the kick (the owner's answer n1212b-q-rejoin-dampener-frame), with the
        // hull's middle, which its coast falls by the pull at (rejoin-coast-jump).
        for (ServerPlayer guest : crew) {
            if (riders.contains(guest)) {
                com.voidreclaimer.flight.ShipFrame.carried(guest, id, end.velocity().scale(1 / 20.0), to);
                // And the place the server waits for their client to confirm moves with the hull, so vanilla's resend of the carry's
                // teleport lands on it, not where the hull was at the carry (rejoin-resend-place).
                CarriedResend.carried(guest, level, id, ShipKinematics.inHull(guest.position(), to, turnNow));
            }
            // Their place in the hull's own coordinates as it woke and after the carry, so a play test's log alone shows whether they kept
            // it on a turning deck (catchup-log-hull-place); not carried, it shows how far the hull went from them.
            Vec3 then = placeAtWake.get(guest);
            Vec3 after = ShipKinematics.inHull(guest.position(), to, turnNow);
            VoidReclaimer.LOGGER.info("The guest {} of the vessel {} ({}) was {}: at {} in its hull {}, {} after the carry, {} blocks apart{}",
                    guest.getGameProfile().getName(), ship.getName(), id, riders.contains(guest) ? "carried" : "not carried",
                    shortly(then), fromLine.contains(guest) ? "as they logged out" : "as it woke", shortly(after), String.format(java.util.Locale.ROOT, "%.2f", then.distanceTo(after)),
                    placeKept.get(guest) == then ? "" : ", set off the Helm's chair they were left in");
        }
        ShipSpeed.set(ship, end.velocity());
    }

    /** {@code at} to one decimal place, for a log line. */
    private static String shortly(Vec3 at) {
        return String.format(java.util.Locale.ROOT, "(%.1f, %.1f, %.1f)", at.x, at.y, at.z);
    }

    /**
     * Whether an armed guest of {@code vessel} in {@code level} has a teleport their client has not confirmed yet: a client loading the world
     * after its login answers its first teleport only once it is through (bh5-kick-resend).
     */
    private static boolean crewUnsettled(ServerLevel level, UUID vessel) {
        for (ServerPlayer guest : CrewAway.armedFor(level, vessel)) {
            if (((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) guest.connection).void_reclaimer$awaitingPosition() != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * The speed an armed guest's client is sent to add, blocks a second: the hull's speed after the catch-up, {@code hullSpeed}, less the
     * guest's own, {@code ownPerTick} (blocks a tick, as {@code FlightTracker.motion} reads it), as their client came back from the logout at
     * rest and holds none of the hull's (bh5-rejoin-kick).
     */
    static Vec3 guestKick(Vec3 hullSpeed, Vec3 ownPerTick) {
        return hullSpeed.subtract(ownPerTick.scale(20.0));
    }

    /**
     * Whether {@code ship} is joined to anything, so it stays where it woke (the owner, n1129j-catchup-joined): held by, or holding with, a clamp,
     * a tug or a bay ({@link Jumps#joined}), or tied by one of Simulated's own blocks to another hull or to the world ({@link JoinedHulls}: a
     * rope, a spring, a swivel bearing, a docking connector). The catch-up moves one hull alone, so it would stretch such a joint over its
     * whole way (catchup-joined). The dear question comes last: it reads every joint aboard.
     */
    private static boolean joined(ServerLevel level, ServerSubLevel ship) {
        if (Jumps.joined(level, ship) || com.voidreclaimer.station.BayHolds.heldOrKept(level, ship)) {
            return true;
        }
        JoinedHulls chain = JoinedHulls.of(level, ship);
        return chain.hulls().size() > 1 || chain.tied();
    }

    /**
     * Whether another loaded vessel's box comes within {@link Jumps#CARRY_MARGIN} of {@code ship}'s: one parked against it and joined to it
     * by nothing, which stays where it woke rather than be caught up alone and wake far from it (n1129l-wake-touching). The boxes are a turned
     * hull's axis-aligned ones, so a turned vessel near another can count as touching it: it stays, the safe side.
     */
    static boolean touching(ServerLevel level, ServerSubLevel ship) {
        AABB near = box(ship).inflate(Jumps.CARRY_MARGIN);
        for (ServerSubLevel other : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (other != ship && !other.isRemoved() && near.intersects(box(other))) {
                return true;
            }
        }
        return false;
    }

    /** The hull's farthest block from its middle: the inner band's gate is the hull's box, not its middle. */
    private static double inset(ServerSubLevel ship, Vec3 middle) {
        AABB box = box(ship);
        double inset = 0;
        for (double x : new double[] {box.minX, box.maxX}) {
            for (double y : new double[] {box.minY, box.maxY}) {
                for (double z : new double[] {box.minZ, box.maxZ}) {
                    inset = Math.max(inset, new Vec3(x, y, z).distanceTo(middle));
                }
            }
        }
        return inset;
    }

    private static Vec3 middle(ServerSubLevel ship) {
        Vector3d at = ship.logicalPose().position();
        return new Vec3(at.x, at.y, at.z);
    }

    /**
     * {@code ship}'s hull's box in the world now: its plot's blocks posed where it is, as Sable makes its own box. Sable's box
     * ({@code boundingBox()}) is the one it made at its last step, a tick behind a moving vessel (2.5 blocks at 50 b/s), so a height limit,
     * a landing or the riders read from it would be that far off: a deck rising at 50 b/s stopped its middle above the level's top.
     */
    public static AABB box(ServerSubLevel ship) {
        var plot = ship.getPlot() == null ? null : ship.getPlot().getBoundingBox();
        if (plot == null) {
            var b = ship.boundingBox();
            return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
        }
        var pose = ship.logicalPose();
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (int x : new int[] {plot.minX(), plot.maxX() + 1}) {
            for (int y : new int[] {plot.minY(), plot.maxY() + 1}) {
                for (int z : new int[] {plot.minZ(), plot.maxZ() + 1}) {
                    Vec3 at = pose.transformPosition(new Vec3(x, y, z));
                    minX = Math.min(minX, at.x);
                    minY = Math.min(minY, at.y);
                    minZ = Math.min(minZ, at.z);
                    maxX = Math.max(maxX, at.x);
                    maxY = Math.max(maxY, at.y);
                    maxZ = Math.max(maxZ, at.z);
                }
            }
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BEHIND.clear();
        LAST.clear();
    }
}
