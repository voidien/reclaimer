package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipHitEvent;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.debug.SweepTrace;
import com.voidreclaimer.ship.ShipCrash;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Sweeps fast ships' paths (config {@code ships.sweepFastShips}), a step of {@link ShipLayer} before each of Sable's physics steps. Sable
 * checks for contacts once a step, so a ship that goes further in a step than its own thickness and a wall's passes straight through
 * the wall. Before each step, a ship whose speed would carry it more than {@link ShipSpeedLimit#SAFE_STEP} of a block has its boxes
 * ({@link ShipShape}) swept along the step's move against the world's blocks and other ships ({@link ShipSweep}), each going its own move.
 *
 * <p>A ship that would meet something partway through the step is slowed for that step only, so it ends the step just touching it, a
 * little way in, and is given its speed back after: Sable's contact sees a ship only once it touches (measured: put even 0.02 short, it
 * passed through). At the next step's start it is touching and still closing, a meeting at once, and what drives the two together at the
 * point they meet is taken off, shared by their masses: a crash with no bounce, unless an addon gives it one or shares it otherwise
 * ({@link ShipHitEvent}). Sable only slows a hit on an edge (from 200 to 110 blocks
 * a second, and on through the wall), so the sweep makes the stop itself. A ship already in something may stay as deep as it is: sliding
 * along a wall is swept like open space, and going deeper is a meeting at once. No ship is moved, only slowed, so every ship stays at the
 * same moment of the step; every fast ship is swept again while anything changed, each against the others' speeds as they now are, so a
 * ship pushing another into a wall is held up with it. Through Sable's public API only. The owner's choice of 2026-11-05: cheapest per
 * tick, so ships can go 200 blocks a second at Sable's two steps a tick.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipSweeper {
    /** How long a ship's shape is kept, in ticks, unless its mass changes first: a block broken or added changes its mass. */
    static final int SHAPE_TICKS = 20;
    /** How far into what it meets a ship is put, at least, in blocks: Sable's contact stopped one put 0.02 in and missed one 0.02 short. */
    static final double LEAST_OVERLAP = 0.01;
    /** And at least this many of Sable's rounding steps where the ship is, so its rounding of the new place can't leave a gap. */
    static final double ROUNDINGS = 2.0;
    /** Room around a ship's path where blocks and ships are looked for, in blocks. */
    static final double MARGIN = 0.1;
    /** How many meetings one ship's step can have, each sweeping what speed was left after the last. */
    static final int ROUNDS = 4;
    /**
     * How many times every fast ship is swept in a step while any stop changed something. A ship pushing another into a wall loses half
     * its speed each time it meets the one it pushes, so it takes a few before it is slow enough for Sable's contact.
     */
    static final int PASSES = 8;
    private static final Vector3dc STILL = new Vector3d();
    /** What the trace calls the world's blocks. */
    private static final String WORLD = "the world";

    /** What the sweep has done with a ship, for the readout. */
    public static final class Sweeps {
        public long fastSteps;
        /** Meetings ahead in a step: the ship was slowed for the step to end it just touching. */
        public long swept;
        /** Meetings at once: touching or in something and driving deeper, stopped where it was. */
        public long stopped;
        public double lastTime = Double.NaN;
        public long lastMicros;
        /** All its sweeps together, in microseconds. */
        public long totalMicros;
        /** Steps whose passes ran out while a stop still changed something: what was left went unswept. */
        public long ranOut;
    }

    private record Shape(long tick, double mass, List<AABB> plot) {}

    /** One ship for one step: its speeds, and how much of its step it goes this step, kept here and not read back from Sable mid-step. */
    private static final class Moving {
        final ServerSubLevel ship;
        final RigidBodyHandle handle;
        /** The share of its step it goes this step, 0 to 1: less to end the step just touching what it would meet. */
        double share = 1.0;
        final Vector3d velocity;
        final Vector3d spin;
        final double mass;
        final Vec3 centre;
        /** Its speed before the sweep, for the trace. */
        final double speed;
        /** This step in its trace, once the sweep has done anything with it. */
        @Nullable SweepTrace.Step traced;
        /**
         * The way into the wall it is held against this step, or null: it was stopped against the world's blocks, or against a held ship it
         * pressed toward that one's wall. Until the step ends a ship pressing it toward that wall meets it as the wall.
         */
        @Nullable Vector3d heldInto;

        Moving(ServerSubLevel ship, RigidBodyHandle handle) {
            this.ship = ship;
            this.handle = handle;
            this.velocity = handle.getLinearVelocity(new Vector3d());
            this.speed = velocity.length();
            this.spin = handle.getAngularVelocity(new Vector3d());
            var tracker = ship.getMassTracker();
            this.mass = tracker == null || tracker.getMass() <= 0.0 ? ShipCrash.NO_MASS : tracker.getMass();
            this.centre = ShipHistory.centreOfMass(ship);
        }

        /** How fast the point {@code at} on this ship goes. */
        Vector3d pointVelocity(Vector3dc at) {
            Vector3d arm = new Vector3d(at).sub(centre.x, centre.y, centre.z);
            return new Vector3d(velocity).add(new Vector3d(spin).cross(arm));
        }

        /** How far it goes this step. */
        Vector3d step(double seconds) {
            return new Vector3d(velocity).mul(seconds * share);
        }

        /** Its boxes in the world now, read once a step: nothing moves between passes. */
        @Nullable List<BodyBoxes.Box> boxes;
        /**
         * What its boxes could meet at full speed, and whose each is (null for the world's): gathered at its first pass, and again after any
         * stop changed a speed, since a ship sent another way, or faster, can meet what was never gathered.
         */
        @Nullable List<BodyBoxes.Box> near;
        List<Moving> nearOwners = List.of();

        /** This step in its trace, started now if the sweep had done nothing with it yet. */
        SweepTrace.Step traced(ServerLevel level) {
            if (traced == null) {
                traced = new SweepTrace.Step(level.getGameTime(), ShipLayer.stepInTick(level), speed);
            }
            return traced;
        }

        /** Adds {@code change} to its speed, here and in Sable. */
        void push(Vector3dc change) {
            handle.addLinearAndAngularVelocity(change, new Vector3d());
            velocity.add(change);
        }
    }

    private static final Map<LevelAccessor, Map<UUID, Shape>> SHAPES = new ConcurrentHashMap<>();
    /**
     * What a ship slowed for a step gets back after it, and the speed it should have come out of the step with, to see what Sable did; and
     * the step in its trace.
     */
    private record Held(Vector3d back, Vector3d expected, SweepTrace.Step traced) {}

    /** What each ship slowed for a step gets back after it. */
    private static final Map<LevelAccessor, Map<UUID, Held>> GIVE_BACK = new ConcurrentHashMap<>();
    /** A change in a slowed ship's speed over its step bigger than this, in blocks a second, is a contact's doing, not a thruster's. */
    static final double CONTACT_CHANGE = 1.0;
    /** A slowing smaller than this share is rounding, not a change. */
    static final double NO_CHANGE = 1.0E-6;
    private static final Map<LevelAccessor, Map<UUID, Sweeps>> SWEEPS = new ConcurrentHashMap<>();
    private static final Map<LevelAccessor, Map<UUID, SweepTrace>> TRACES = new ConcurrentHashMap<>();
    /** How long a meeting stays drawn in the ship overlay, in ticks: long enough to turn and look, or to freeze time in photo mode. */
    static final int SIGHT_TICKS = 100;
    /** How many meetings of one ship stay drawn. */
    static final int SIGHTS_KEPT = 4;
    private static final Map<LevelAccessor, Map<UUID, Deque<Sight>>> SIGHTS = new ConcurrentHashMap<>();

    /**
     * A meeting that changed something, for the ship overlay to draw: the ship's box that met where it set out and where it met, the box it
     * met (moved as far as it went by then), the point where they met and the way in, all in the world.
     */
    public record Sight(long tick, List<Vec3> from, List<Vec3> met, List<Vec3> obstacle, Vec3 at, Vec3 into, String label) {}

    private ShipSweeper() {}

    /** Before one physics step of {@code seconds} in {@code level}: every ship fast enough to pass through a wall is swept. */
    static void beforeStep(ServerLevel level, double seconds) {
        if (!Config.SHIP_SWEEP.get() || ShipSpeedLimit.measuring) {
            return;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        Map<UUID, Moving> movings = new LinkedHashMap<>();
        boolean anyFast = false;
        for (SubLevel any : new ArrayList<>(container.getAllSubLevels())) {
            if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid()) {
                continue;
            }
            Moving moving = new Moving(ship, handle);
            movings.put(ship.getUniqueId(), moving);
            anyFast |= fast(moving, seconds);
        }
        if (!anyFast) {
            return;
        }
        Set<Moving> stopped = new HashSet<>();
        for (int pass = 0; pass < PASSES; pass++) {
            boolean changed = false;
            stopped.clear();
            for (Moving moving : movings.values()) {
                if (fast(moving, seconds)) {
                    changed |= sweep(level, container, moving, movings, seconds, pass, stopped);
                }
            }
            if (!changed) {
                break;
            }
            // A stop sent a ship another way, or faster: it, and every ship that gathered it, gather again along the speeds as they now are.
            if (!stopped.isEmpty()) {
                for (Moving moving : movings.values()) {
                    if (stopped.contains(moving) || moving.nearOwners.stream().anyMatch(stopped::contains)) {
                        moving.near = null;
                    }
                }
            }
            if (pass == PASSES - 1) {
                // Out of passes with something still changing: whatever is still closing goes into Sable's step unswept. Counted for the readout.
                for (Moving moving : movings.values()) {
                    if (moving.traced != null && moving.traced.passes == PASSES) {
                        moving.traced.ranOut = true;
                        SWEEPS.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).computeIfAbsent(moving.ship.getUniqueId(), id -> new Sweeps()).ranOut++;
                    }
                }
            }
        }
        Map<UUID, Held> giveBack = GIVE_BACK.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        Map<UUID, SweepTrace> traces = TRACES.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        for (Moving moving : movings.values()) {
            SweepTrace.Step traced = moving.traced;
            if (moving.share < 1.0) {
                Vector3d held = new Vector3d(moving.velocity).mul(1.0 - moving.share);
                moving.handle.addLinearAndAngularVelocity(new Vector3d(held).negate(), new Vector3d());
                giveBack.put(moving.ship.getUniqueId(), new Held(held, new Vector3d(moving.velocity).mul(moving.share), traced));
                if (traced != null) {
                    traced.held = held.length();
                }
            }
            if (traced != null) {
                traced.share = moving.share;
                traced.after = moving.velocity.length();
                traces.computeIfAbsent(moving.ship.getUniqueId(), id -> new SweepTrace()).record(traced);
            }
        }
    }

    /** After the step: a ship slowed for it gets its speed back (from {@link ShipLayer}, after the precision corrector has had the step). */
    static void afterStep(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle) {
        Map<UUID, Held> giveBack = GIVE_BACK.get(level);
        Held held = giveBack == null ? null : giveBack.remove(ship.getUniqueId());
        if (held == null) {
            return;
        }
        // A contact in the step that took speed off against what was held back: that part is not given back, or the contact is undone.
        Vector3d change = handle.getLinearVelocity(new Vector3d()).sub(held.expected());
        Vector3d back = new Vector3d(held.back());
        if (change.length() > CONTACT_CHANGE && change.dot(back) < 0.0) {
            Vector3d along = new Vector3d(change).normalize();
            back.sub(new Vector3d(along).mul(back.dot(along)));
        }
        handle.addLinearAndAngularVelocity(back, new Vector3d());
        if (held.traced() != null) {
            held.traced().given = back.length();
            held.traced().took = new Vector3d(held.back()).sub(back).length();
        }
    }

    /**
     * Whether {@code moving}'s speed carries it far enough in a step to pass through a wall, at full speed: a ship slowed for this step is
     * swept again while anything changes, so its plan follows its neighbours'. The sweep follows ships along their speed only.
     */
    private static boolean fast(Moving moving, double seconds) {
        return moving.velocity.length() * seconds > ShipSpeedLimit.SAFE_STEP;
    }

    /**
     * Sweeps one ship's step in pass {@code pass}, from 0: whether its speed, its share of the step or another ship's speed changed. The
     * ships a stop changed go in {@code stopped}, so they and whoever gathered them gather again before the next pass.
     */
    private static boolean sweep(ServerLevel level, SubLevelContainer container, Moving moving, Map<UUID, Moving> movings, double seconds, int pass,
                                 Set<Moving> stopped) {
        long start = System.nanoTime();
        Sweeps sweeps = SWEEPS.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).computeIfAbsent(moving.ship.getUniqueId(), id -> new Sweeps());
        SweepTrace.Step traced = moving.traced(level);
        traced.fast = true;
        traced.passes = pass + 1;
        if (moving.boxes == null) {
            // Once a step, however many passes it takes.
            sweeps.fastSteps++;
            Pose3dc pose = moving.ship.logicalPose();
            List<BodyBoxes.Box> boxes = new ArrayList<>();
            for (AABB part : shape(level, moving.ship, moving.mass)) {
                boxes.add(BoxCollision.onShip(pose, part));
            }
            moving.boxes = boxes;
        }
        if (moving.near == null) {
            // At its first pass, and after any stop: along its speed as it is now.
            List<BodyBoxes.Box> near = new ArrayList<>();
            List<Moving> nearOwners = new ArrayList<>();
            if (!moving.boxes.isEmpty()) {
                gather(level, container, moving, moving.boxes, new Vector3d(moving.velocity).mul(seconds), movings, seconds, near, nearOwners);
            }
            moving.near = near;
            moving.nearOwners = nearOwners;
            traced.worldBoxes = (int) nearOwners.stream().filter(owner -> owner == null).count();
            traced.shipBoxes = nearOwners.size() - traced.worldBoxes;
        }
        List<BodyBoxes.Box> boxes = moving.boxes;
        boolean changed = false;
        if (!boxes.isEmpty()) {
            // Gathered at full speed; each pass sees the others' steps as they now are.
            List<ShipSweep.Obstacle> obstacles = new ArrayList<>(moving.near.size());
            for (int i = 0; i < moving.near.size(); i++) {
                Moving owner = moving.nearOwners.get(i);
                obstacles.add(ShipSweep.Obstacle.of(moving.near.get(i), owner == null ? STILL : owner.step(seconds)));
            }
            Vector3d full = new Vector3d(moving.velocity).mul(seconds);
            Set<Integer> skip = new HashSet<>();
            for (int round = 0; round < ROUNDS; round++) {
                Vector3d step = moving.step(seconds);
                Optional<ShipSweep.Hit> found = ShipSweep.firstHit(boxes, step, obstacles, skip);
                if (found.isEmpty()) {
                    break;
                }
                ShipSweep.Hit hit = found.get();
                ShipSweep.Obstacle obstacle = obstacles.get(hit.obstacle());
                Moving owner = moving.nearOwners.get(hit.obstacle());
                Vector3dc into = hit.into();
                if (hit.time() == 0.0) {
                    // Touching and closing: where they touch, inside both, both turning as they go.
                    Vector3d at = ShipSweep.touching(boxes.get(hit.box()), obstacle.box());
                    Vector3d relative = moving.pointVelocity(at);
                    Vector3d straight = new Vector3d(moving.velocity);
                    if (owner != null) {
                        relative.sub(owner.pointVelocity(at));
                        straight.sub(owner.velocity);
                    }
                    // Never more than they close in a straight line: a turn alone must not kick a ship off what it touches.
                    double closing = ShipSweep.closing(relative, straight, into);
                    if (closing > 0.0) {
                        stop(level, moving, owner, boxes.get(hit.box()), obstacle, at, into, closing, pass, stopped);
                        // Its speed has changed: the rest of this pass goes by the new one, and the next pass gathers again along it.
                        full.set(moving.velocity).mul(seconds);
                        sweeps.stopped++;
                        sweeps.lastTime = 0.0;
                        changed = true;
                        skip.add(hit.obstacle());
                        continue;
                    }
                }
                // Slowed for the step so that, at its end, it is as far into the other as where they meet and a little more: going no
                // further along the way in than the other goes, slowed or not.
                double ours = full.dot(into);
                double theirs = obstacle.step().dot(into);
                if (ours <= 1.0E-9 || moving.share * ours - theirs <= 0.0) {
                    traced.unchanged++;
                    skip.add(hit.obstacle());
                    continue;
                }
                double overlap = Math.max(LEAST_OVERLAP, ROUNDINGS * ShipKinematics.roundingStep(moving.centre));
                double share = (theirs + hit.time() * (moving.share * ours - theirs) + overlap) / ours;
                share = Math.max(0.0, Math.min(moving.share, share));
                if (share < moving.share * (1.0 - NO_CHANGE)) {
                    moving.share = share;
                    sweeps.swept++;
                    sweeps.lastTime = hit.time();
                    traced.events.add(new SweepTrace.Slowed(pass + 1, owner == null ? WORLD : name(owner.ship), hit.time(), share));
                    BodyBoxes.Box metBox = boxes.get(hit.box()).moved(vec(step.mul(hit.time(), new Vector3d())));
                    Vector3d at = ShipSweep.touching(metBox, obstacle.box().moved(vec(new Vector3d(obstacle.step()).mul(hit.time()))));
                    sight(level, moving, boxes.get(hit.box()), hit.time(), step, obstacle, at, into, String.format(Locale.ROOT,
                            "met %s %.2f through, goes %.3f", owner == null ? WORLD : name(owner.ship), hit.time(), share));
                    changed = true;
                } else {
                    traced.unchanged++;
                }
                skip.add(hit.obstacle());
            }
        }
        sweeps.lastMicros = (System.nanoTime() - start) / 1000;
        sweeps.totalMicros += sweeps.lastMicros;
        traced.micros += sweeps.lastMicros;
        return changed;
    }

    /**
     * Stops {@code moving}, touching {@code owner} (null for the world's blocks) at {@code at} and closing at {@code closing} along
     * {@code into}: what drives them together there is taken off, shared by their masses unless an addon says otherwise
     * ({@link ShipHitEvent}), and the ships it changed go in {@code changed}.
     *
     * <p>A ship stopped against the world is held against it for the rest of the step, and so is one stopped against a held ship it pressed
     * toward that one's wall. A ship pressing a held one toward its wall meets it as the wall: it takes the whole stop, and the held one,
     * squeezed, loses any speed away from its wall first (its bounce), so nothing gains speed between a ship and a wall, and a light ship
     * between a heavy one and a wall doesn't rattle faster and faster. A ship pushed into a wall stays there and the one pushing it stops
     * too, in two passes. A held ship met any other way, side-on along its wall or by a ship not going toward it, is shared by mass like any
     * other.
     */
    private static void stop(ServerLevel level, Moving moving, @Nullable Moving owner, BodyBoxes.Box box, ShipSweep.Obstacle obstacle, Vector3dc at,
                             Vector3dc into, double closing, int pass, Set<Moving> changed) {
        Moving hitter = moving;
        Moving hit = owner;
        Vector3d way = new Vector3d(into);
        // A held ship that a free one presses toward its wall: the free one is hitting it, whichever was swept.
        if (owner != null && moving.heldInto != null && owner.heldInto == null && ShipSweep.pressing(new Vector3d(into).negate(), moving.heldInto, owner.velocity)) {
            hitter = owner;
            hit = moving;
            way.negate();
        }
        boolean fixed = hit == null || hit.heldInto != null && hitter.heldInto == null && ShipSweep.pressing(way, hit.heldInto, hitter.velocity);
        if (hit != null && fixed) {
            double leaving = ShipSweep.leaving(hit.velocity, hit.heldInto);
            if (leaving > 0.0) {
                hit.push(new Vector3d(hit.heldInto).mul(leaving));
                hit.traced(level).events.add(new SweepTrace.Pushed(pass + 1, "its wall, squeezed by " + name(hitter.ship), leaving));
                changed.add(hit);
            }
            closing = ShipSweep.closing(hitter.pointVelocity(at).sub(hit.pointVelocity(at)), new Vector3d(hitter.velocity).sub(hit.velocity), way);
            if (closing <= 0.0) {
                return;
            }
        }
        double share = fixed ? 1.0 : hit.mass / (hitter.mass + hit.mass);
        double bounce = 0.0;
        if (closing >= ShipHitEvent.LEAST_CLOSING) {
            ShipHitEvent event = ask(new ShipHitEvent(level, hitter.ship.getUniqueId(), hit == null ? null : hit.ship.getUniqueId(), vec(at), vec(way),
                    closing, hitter.mass, fixed ? Double.POSITIVE_INFINITY : hit.mass, share));
            if (event != null) {
                share = event.getShare();
                bounce = event.getBounce();
            }
        }
        // Whatever the share, they stop closing along the way in, and part at the bounce's share of how fast they closed.
        double taken = closing * (1.0 + bounce);
        hitter.push(new Vector3d(way).mul(-taken * share));
        changed.add(hitter);
        String against = hit == null ? WORLD : name(hit.ship) + (fixed ? " (held)" : "");
        hitter.traced(level).events.add(new SweepTrace.Stopped(pass + 1, against, closing, taken * share));
        if (hit != null && share < 1.0) {
            hit.push(new Vector3d(way).mul(taken * (1.0 - share)));
            hit.traced(level).events.add(new SweepTrace.Pushed(pass + 1, name(hitter.ship), taken * (1.0 - share)));
            changed.add(hit);
        }
        // Bounced or not: a light ship that bounced off a wall into a heavy one pressing it would rattle between them, faster each time,
        // where held it is squeezed still.
        if (fixed && hitter.heldInto == null) {
            hitter.heldInto = way;
        }
        String label = (hitter == moving ? "stopped against " + against : "pressed " + name(moving.ship) + " into its wall: " + name(hitter.ship) + " stopped")
                + String.format(Locale.ROOT, ", closing %.1f", closing) + (bounce > 0.0 ? String.format(Locale.ROOT, ", bounce %.2f", bounce) : "");
        sight(level, moving, box, 0.0, new Vector3d(), obstacle, at, into, label);
    }

    /** Where the handlers' exceptions already logged were thrown, so one that throws at every hit is logged once. */
    private static final Set<String> THROWN = ConcurrentHashMap.newKeySet();

    /** Asks the addons about a hit; null if a handler threw, and the hit stays a dead stop shared by mass. */
    @Nullable
    private static ShipHitEvent ask(ShipHitEvent event) {
        try {
            return NeoForge.EVENT_BUS.post(event);
        } catch (RuntimeException | LinkageError | StackOverflowError thrown) {
            StackTraceElement[] trace = thrown.getStackTrace();
            if (THROWN.add(thrown.getClass().getName() + " at " + (trace.length == 0 ? "?" : trace[0].toString()))) {
                VoidReclaimer.LOGGER.error("A handler of ShipHitEvent threw; the hit stays a dead stop shared by mass", thrown);
            }
            return null;
        }
    }

    /** Keeps a meeting of {@code moving}'s {@code box}, {@code time} through its {@code step}, for the ship overlay. */
    private static void sight(ServerLevel level, Moving moving, BodyBoxes.Box box, double time, Vector3dc step, ShipSweep.Obstacle obstacle, Vector3dc at,
                              Vector3dc into, String label) {
        Deque<Sight> sights = SIGHTS.computeIfAbsent(level, key -> new ConcurrentHashMap<>())
                .computeIfAbsent(moving.ship.getUniqueId(), id -> new ConcurrentLinkedDeque<>());
        sights.addLast(new Sight(level.getGameTime(), BodyBoxes.corners(box), BodyBoxes.corners(box.moved(vec(new Vector3d(step).mul(time)))),
                BodyBoxes.corners(obstacle.box().moved(vec(new Vector3d(obstacle.step()).mul(time)))), vec(at), vec(into), label));
        while (sights.size() > SIGHTS_KEPT) {
            sights.pollFirst();
        }
    }

    private static Vec3 vec(Vector3dc v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    /**
     * What {@code moving}'s {@code boxes} could meet going {@code step}: the world's blocks along each box's own path, and the blocks of
     * other ships whose own step could bring them into it, each merged into a few boxes ({@link ShipShape}).
     */
    private static void gather(ServerLevel level, SubLevelContainer container, Moving moving, List<BodyBoxes.Box> boxes, Vector3dc step,
                               Map<UUID, Moving> movings, double seconds, List<BodyBoxes.Box> obstacles, List<Moving> owners) {
        List<AABB> reaches = new ArrayList<>();
        AABB all = null;
        for (BodyBoxes.Box box : boxes) {
            AABB reach = box.bounds().expandTowards(step.x(), step.y(), step.z()).inflate(MARGIN);
            reaches.add(reach);
            all = all == null ? reach : all.minmax(reach);
        }
        Set<BlockPos> cubes = new HashSet<>();
        List<AABB> parts = new ArrayList<>();
        LongSet seen = new LongOpenHashSet();
        for (AABB reach : reaches) {
            // Sable keeps ships' blocks in plots in the same level: those are ships, not the world.
            collect(level, reach, seen, pos -> !Ships.inPlots(level, pos), cubes, parts);
        }
        for (AABB part : ShipShape.boxes(cubes, parts)) {
            obstacles.add(BodyBoxes.Box.of(part));
            owners.add(null);
        }
        // Another ship coming the other way can be up to a step of the limit outside the path now, or of the fastest ship, if a stop sent
        // one faster.
        double fastest = ShipSpeedLimit.limit(level);
        for (Moving any : movings.values()) {
            fastest = Math.max(fastest, any.velocity.length());
        }
        double further = fastest * seconds;
        for (SubLevelAccess near : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(all.inflate(further)))) {
            if (!(near instanceof ServerSubLevel other) || other == moving.ship || other.isRemoved()) {
                continue;
            }
            Moving theirs = movings.get(other.getUniqueId());
            if (theirs == null) {
                continue;
            }
            // At full speed, so whatever their share becomes they are among what was gathered.
            Vector3d theirStep = new Vector3d(theirs.velocity).mul(seconds);
            Pose3dc theirPose = other.logicalPose();
            Set<BlockPos> theirCubes = new HashSet<>();
            List<AABB> theirParts = new ArrayList<>();
            LongSet theirSeen = new LongOpenHashSet();
            var plot = other.getPlot();
            for (AABB reach : reaches) {
                AABB where = reach.expandTowards(-theirStep.x, -theirStep.y, -theirStep.z);
                collect(level, inPlot(theirPose, where), theirSeen, pos -> container.getPlot(new ChunkPos(pos)) == plot, theirCubes, theirParts);
            }
            for (AABB part : ShipShape.boxes(theirCubes, theirParts)) {
                obstacles.add(BoxCollision.onShip(theirPose, part));
                owners.add(theirs);
            }
        }
    }

    /** Sorts the solid blocks in {@code reach} that {@code keep} keeps, and {@code seen} hasn't had, into whole cubes and other parts. */
    private static void collect(ServerLevel level, AABB reach, LongSet seen, Predicate<BlockPos> keep, Set<BlockPos> cubes, List<AABB> parts) {
        BoxCollision.solidParts(level, reach, seen, (pos, part) -> {
            if (!keep.test(pos)) {
                return;
            }
            if (isCube(part)) {
                cubes.add(pos.immutable());
            } else {
                parts.add(part.move(pos));
            }
        });
    }

    private static boolean isCube(AABB part) {
        return part.minX == 0 && part.minY == 0 && part.minZ == 0 && part.maxX == 1 && part.maxY == 1 && part.maxZ == 1;
    }

    /** {@code ship}'s shape in its own coordinates, from its plot's blocks, read again every {@link #SHAPE_TICKS} or when its mass changes. */
    private static List<AABB> shape(ServerLevel level, ServerSubLevel ship, double mass) {
        Map<UUID, Shape> shapes = SHAPES.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        Shape shape = shapes.get(ship.getUniqueId());
        long now = level.getGameTime();
        if (shape == null || now - shape.tick() >= SHAPE_TICKS || Math.abs(shape.mass() - mass) > 1.0E-6 * Math.max(1.0, mass)) {
            Set<BlockPos> cubes = new HashSet<>();
            List<AABB> parts = new ArrayList<>();
            for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
                LevelChunk chunk = holder.getChunk();
                var box = holder.getBoundingBox();
                if (chunk == null || box == null) {
                    continue;
                }
                // The holder's box is chunk-local in x and z, its y absolute (as StationAssembly.blocksOf reads it).
                int originX = holder.getPos().getMinBlockX();
                int originZ = holder.getPos().getMinBlockZ();
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    for (int y = box.minY(); y <= box.maxY(); y++) {
                        for (int z = box.minZ(); z <= box.maxZ(); z++) {
                            BlockPos pos = new BlockPos(originX + x, y, originZ + z);
                            BlockState state = chunk.getBlockState(pos);
                            if (state.isAir()) {
                                continue;
                            }
                            VoxelShape collision = state.getCollisionShape(level, pos);
                            if (collision.isEmpty()) {
                                continue;
                            }
                            if (collision == Shapes.block()) {
                                cubes.add(pos);
                            } else {
                                collision.toAabbs().forEach(part -> parts.add(part.move(pos)));
                            }
                        }
                    }
                }
            }
            shape = new Shape(now, mass, ShipShape.boxes(cubes, parts));
            shapes.put(ship.getUniqueId(), shape);
        }
        return shape.plot();
    }

    /** {@code world}, a box in the world, as the box that holds it in a ship's own coordinates. */
    private static AABB inPlot(Pose3dc pose, AABB world) {
        AABB plot = null;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 at = new Vec3((corner & 1) == 0 ? world.minX : world.maxX, (corner & 2) == 0 ? world.minY : world.maxY, (corner & 4) == 0 ? world.minZ : world.maxZ);
            Vec3 local = pose.transformPositionInverse(at);
            plot = plot == null ? new AABB(local, local) : plot.minmax(new AABB(local, local));
        }
        return plot;
    }

    /** What the sweep has done with {@code ship}, or null. */
    @Nullable
    public static Sweeps sweeps(ServerSubLevel ship) {
        Map<UUID, Sweeps> sweeps = SWEEPS.get(ship.getLevel());
        return sweeps == null ? null : sweeps.get(ship.getUniqueId());
    }

    /** {@code ship}'s last steps in the sweep, or null if the sweep has done nothing with it. */
    @Nullable
    public static SweepTrace trace(ServerSubLevel ship) {
        Map<UUID, SweepTrace> traces = TRACES.get(ship.getLevel());
        return traces == null ? null : traces.get(ship.getUniqueId());
    }

    /** {@code ship}'s meetings in the last {@link #SIGHT_TICKS} ticks, oldest first, for the ship overlay. */
    public static List<Sight> sights(ServerSubLevel ship) {
        Map<UUID, Deque<Sight>> sights = SIGHTS.get(ship.getLevel());
        Deque<Sight> kept = sights == null ? null : sights.get(ship.getUniqueId());
        if (kept == null) {
            return List.of();
        }
        long now = ship.getLevel().getGameTime();
        return kept.stream().filter(sight -> now - sight.tick() <= SIGHT_TICKS).toList();
    }

    /** What the trace calls {@code ship}: its name and the start of its id, since ships can share a name, or the id alone. */
    public static String name(ServerSubLevel ship) {
        String id = ship.getUniqueId().toString().substring(0, 8);
        return ship.getName() == null || ship.getName().isEmpty() ? id : ship.getName() + " (" + id + ")";
    }

    static void keepOnly(ServerLevel level, Set<UUID> here) {
        for (Map<LevelAccessor, ? extends Map<UUID, ?>> all : List.of(SHAPES, SWEEPS, GIVE_BACK, TRACES, SIGHTS)) {
            Map<UUID, ?> ships = all.get(level);
            if (ships != null) {
                ships.keySet().retainAll(here);
            }
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        SHAPES.remove(event.getLevel());
        SWEEPS.remove(event.getLevel());
        GIVE_BACK.remove(event.getLevel());
        TRACES.remove(event.getLevel());
        SIGHTS.remove(event.getLevel());
    }
}
