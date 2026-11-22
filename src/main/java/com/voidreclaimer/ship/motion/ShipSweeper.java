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
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.joml.Matrix3d;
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
    /**
     * How much further than its middle a corner of a turning ship's piece may go in a step, in blocks: its boxes are cut into pieces this
     * fine for the sweep ({@link ShipSweep#pieces}), each swept along how fast its own middle goes.
     */
    static final double SPIN_TOLERANCE = 0.25;
    /** How many meetings one ship's step can have, each sweeping what speed was left after the last. */
    static final int ROUNDS = 4;
    /**
     * How many times every fast ship is swept in a step while any stop changed something. A ship pushing another into a wall loses half
     * its speed each time it meets the one it pushes, so it takes a few before it is slow enough for Sable's contact.
     */
    static final int PASSES = 8;
    /**
     * How many passes the sweep makes at most, {@link #PASSES} unless {@code debug sweep passes} says otherwise: fewer forces the hold when
     * they run out, for testing it.
     */
    static volatile int passes = PASSES;

    /** Sets how many passes the sweep makes at most, 1 to 32; {@link #PASSES} again with 0. For {@code debug sweep passes} and tests. */
    public static void setPasses(int count) {
        passes = count <= 0 ? PASSES : Math.max(1, Math.min(32, count));
    }

    /** How many passes the sweep makes at most now. */
    public static int passes() {
        return passes;
    }

    /** A {@code debug sweep passes} lasts while its server runs: the next world opened starts with the usual {@link #PASSES}. */
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        passes = PASSES;
    }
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

    /**
     * One ship for one step: its speeds, and how much of its step it goes this step, kept here and not read back from Sable mid-step. A body
     * of the stop rules ({@link ShipStops}): what they do to its speed reaches Sable too.
     */
    private static final class Moving extends ShipStops.Body {
        final ServerSubLevel ship;
        final RigidBodyHandle handle;
        /** The share of its step it goes this step, 0 to 1: less to end the step just touching what it would meet. */
        double share = 1.0;
        final Vector3d spin;
        final Vec3 centre;
        /**
         * How far its furthest block can be from its centre of mass, from its box in the world: cheap, and up to the square root of 3 too
         * far. Its turn moves no part faster than its spin times this.
         */
        final double boxReach;
        /** The same from its own boxes ({@link #measureReach}), once a step when its box says it could be fast; NaN until then. */
        private double shapeReach = Double.NaN;
        /** Its speed and its spin before the sweep, for the trace. */
        final double speed;
        final double spinStart;
        /** This step in its trace, once the sweep has done anything with it. */
        @Nullable SweepTrace.Step traced;

        Moving(ServerSubLevel ship, RigidBodyHandle handle) {
            super(massOf(ship), handle.getLinearVelocity(new Vector3d()));
            this.ship = ship;
            this.handle = handle;
            this.speed = velocity.length();
            this.spin = handle.getAngularVelocity(new Vector3d());
            this.spinStart = spin.length();
            this.centre = ShipHistory.centreOfMass(ship);
            var box = ship.boundingBox();
            this.boxReach = ShipSweep.farthest(new Vector3d(centre.x, centre.y, centre.z), new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
        }

        /** How far its furthest block can be from its centre of mass: from its own boxes once measured, from its box in the world till then. */
        double reach() {
            return Double.isNaN(shapeReach) ? boxReach : shapeReach;
        }

        /** Whether {@link #reach} is from its own boxes: it is once a step's turn made it matter. */
        boolean reachMeasured() {
            return !Double.isNaN(shapeReach);
        }

        /**
         * Measures {@link #reach} from its own boxes ({@link #shape}, kept for a second), the furthest corner of any: a ring spun for
         * gravity, whose box in the world reaches past its rim, is then fast only when its rim is.
         */
        void measureReach(ServerLevel level) {
            if (!Double.isNaN(shapeReach)) {
                return;
            }
            Pose3dc pose = ship.logicalPose();
            Vector3d middle = new Vector3d(centre.x, centre.y, centre.z);
            double most = 0.0;
            boolean any = false;
            for (AABB part : shape(level, ship, mass)) {
                most = Math.max(most, ShipSweep.farthest(middle, BoxCollision.onShip(pose, part)));
                any = true;
            }
            shapeReach = any ? Math.min(boxReach, most) : boxReach;
        }

        /** Its inverse inertia about the world's axes, as it is turned now; null with no mass tracker (then every axis turns alike). */
        @Nullable
        Matrix3d inverseInertia() {
            var tracker = ship.getMassTracker();
            if (tracker == null) {
                return null;
            }
            // The tracker's is about the ship's own axes, and Sable's spin about the world's: R M R^T.
            Matrix3d turned = new Matrix3d().rotation(Ships.orientation(ship));
            return new Matrix3d(turned).mul(tracker.getInverseInertiaTensor()).mul(turned.transpose());
        }

        /** Adds {@code change} to its spin, here and in Sable (the turn stop). */
        void turn(Vector3dc change) {
            handle.addLinearAndAngularVelocity(new Vector3d(), change);
            spin.add(change);
        }

        private static double massOf(ServerSubLevel ship) {
            var tracker = ship.getMassTracker();
            return tracker == null || tracker.getMass() <= 0.0 ? ShipCrash.NO_MASS : tracker.getMass();
        }

        /** How fast the point {@code at} on this ship goes. */
        Vector3d pointVelocity(Vector3dc at) {
            Vector3d arm = new Vector3d(at).sub(centre.x, centre.y, centre.z);
            return new Vector3d(velocity).add(new Vector3d(spin).cross(arm));
        }

        /** How fast its furthest block can go from its turn alone. */
        double turning() {
            return spin.length() * reach();
        }

        /** How far {@code box} of it goes this step, at its share: its middle's speed, its spin included. */
        Vector3d step(BodyBoxes.Box box, double seconds) {
            return full(box, seconds).mul(share);
        }

        /** How far {@code box} of it would go this step at full speed. */
        Vector3d full(BodyBoxes.Box box, double seconds) {
            return pointVelocity(box.middle()).mul(seconds);
        }

        /** Its boxes cut into pieces fine enough for its spin to be swept ({@link ShipSweep#pieces}). */
        List<BodyBoxes.Box> pieces(List<BodyBoxes.Box> boxes, double seconds) {
            return ShipSweep.pieces(boxes, spin.length(), seconds, SPIN_TOLERANCE);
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
        @Override
        public void push(Vector3dc change) {
            handle.addLinearAndAngularVelocity(change, new Vector3d());
            super.push(change);
        }
    }

    private static final Map<LevelAccessor, Map<UUID, Shape>> SHAPES = new ConcurrentHashMap<>();
    /**
     * What a ship slowed for a step gets back after it, and the speed it should have come out of the step with, to see what Sable did; and
     * the step in its trace.
     */
    private record Held(Vector3d back, Vector3d expected, Vector3d spinBack, Vector3d expectedSpin, double reach, SweepTrace.Step traced) {}

    /** What each ship slowed for a step gets back after it. */
    private static final Map<LevelAccessor, Map<UUID, Held>> GIVE_BACK = new ConcurrentHashMap<>();
    /** A change in a slowed ship's speed over its step bigger than this, in blocks a second, is a contact's doing, not a thruster's. */
    static final double CONTACT_CHANGE = 1.0;
    /** A slowing smaller than this share is rounding, not a change. */
    static final double NO_CHANGE = 1.0E-6;
    private static final Map<LevelAccessor, Map<UUID, Sweeps>> SWEEPS = new ConcurrentHashMap<>();
    private static final Map<LevelAccessor, Map<UUID, SweepTrace>> TRACES = new ConcurrentHashMap<>();
    /** The fastest each ship closed on what it was stopped against, and the tick: for {@code ShipCrash}, so a bounce breaks no more. */
    private static final Map<LevelAccessor, Map<UUID, double[]>> CLOSED = new ConcurrentHashMap<>();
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
        int most = passes;
        Set<Moving> slowed = new HashSet<>();
        for (int pass = 0; pass < most; pass++) {
            boolean changed = false;
            stopped.clear();
            slowed.clear();
            for (Moving moving : movings.values()) {
                if (fast(moving, seconds) && sweep(level, container, moving, movings, seconds, pass, stopped)) {
                    changed = true;
                    slowed.add(moving);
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
            if (pass == most - 1) {
                // Out of passes with something still changing (the stop rules are fuzzed never to come here, ShipStopsTest; debug sweep
                // passes can force it): every ship the last pass changed, its speed or its share of the step, swept or not, is held where it
                // is for this step and given its speed back after, so nothing goes into anything unswept. The ships nothing touched go on as
                // swept. Counted for the readout.
                stopped.addAll(slowed);
                for (Moving moving : stopped) {
                    moving.share = 0.0;
                    moving.traced(level).ranOut = true;
                    SWEEPS.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).computeIfAbsent(moving.ship.getUniqueId(), id -> new Sweeps()).ranOut++;
                }
            }
        }
        Map<UUID, Held> giveBack = GIVE_BACK.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        Map<UUID, SweepTrace> traces = TRACES.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        for (Moving moving : movings.values()) {
            SweepTrace.Step traced = moving.traced;
            if (moving.share < 1.0) {
                // Its turn is held back by the same share as its speed: the sweep sends each part of it by its share of its own step.
                Vector3d held = new Vector3d(moving.velocity).mul(1.0 - moving.share);
                Vector3d heldSpin = new Vector3d(moving.spin).mul(1.0 - moving.share);
                moving.handle.addLinearAndAngularVelocity(new Vector3d(held).negate(), new Vector3d(heldSpin).negate());
                giveBack.put(moving.ship.getUniqueId(), new Held(held, new Vector3d(moving.velocity).mul(moving.share), heldSpin,
                        new Vector3d(moving.spin).mul(moving.share), moving.reach(), traced));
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
        // A contact in the step that took speed off against what was held back: that much is not given back, or the contact is undone. No
        // more than it took: a ship braking or thrusting through a step it was held for still gets the rest back.
        Vector3d change = handle.getLinearVelocity(new Vector3d()).sub(held.expected());
        Vector3d back = new Vector3d(held.back());
        if (change.length() > CONTACT_CHANGE && change.dot(back) < 0.0) {
            Vector3d along = new Vector3d(change).normalize();
            double against = -back.dot(along);
            back.add(new Vector3d(along).mul(Math.min(against, change.length())));
        }
        // The same for its turn: a contact that took spin off against what was held back keeps what it took.
        Vector3d spinChange = handle.getAngularVelocity(new Vector3d()).sub(held.expectedSpin());
        Vector3d spinBack = new Vector3d(held.spinBack());
        if (spinChange.length() * held.reach() > CONTACT_CHANGE && spinChange.dot(spinBack) < 0.0) {
            Vector3d along = new Vector3d(spinChange).normalize();
            double against = -spinBack.dot(along);
            spinBack.add(new Vector3d(along).mul(Math.min(against, spinChange.length())));
        }
        handle.addLinearAndAngularVelocity(back, spinBack);
        if (held.traced() != null) {
            held.traced().given = back.length();
            held.traced().took = new Vector3d(held.back()).sub(back).length();
        }
    }

    /**
     * Whether {@code moving}'s speed and turn could carry a part of it far enough in a step to pass through a wall, at full speed: a ship
     * slowed for this step is swept again while anything changes, so its plan follows its neighbours'. A ship spinning in place is fast
     * when its furthest block is.
     */
    private static boolean fast(Moving moving, double seconds) {
        return fast(moving, moving.velocity, seconds);
    }

    /** The same at {@code velocity}. */
    private static boolean fast(Moving moving, Vector3dc velocity, double seconds) {
        if ((velocity.length() + moving.turning()) * seconds <= ShipSpeedLimit.SAFE_STEP) {
            return false;
        }
        if (moving.spin.lengthSquared() < 1.0E-12 || velocity.length() * seconds > ShipSpeedLimit.SAFE_STEP) {
            return true;
        }
        // Fast only by its turn, going by its box in the world: measured from its own boxes, which reach no further than its blocks.
        moving.measureReach((ServerLevel) moving.ship.getLevel());
        return (velocity.length() + moving.turning()) * seconds > ShipSpeedLimit.SAFE_STEP;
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
        if (Double.isNaN(traced.seconds)) {
            // Why it is swept (debug sweep): what it was doing at the start of the step, which is what made it fast.
            traced.seconds = seconds;
            traced.safeStep = ShipSpeedLimit.SAFE_STEP;
            traced.spin = moving.spinStart;
            traced.reach = moving.reach();
            traced.reachMeasured = moving.reachMeasured();
        }
        if (moving.boxes == null) {
            // Once a step, however many passes it takes.
            sweeps.fastSteps++;
            Pose3dc pose = moving.ship.logicalPose();
            List<BodyBoxes.Box> boxes = new ArrayList<>();
            for (AABB part : shape(level, moving.ship, moving.mass)) {
                boxes.add(BoxCollision.onShip(pose, part));
            }
            moving.boxes = moving.pieces(boxes, seconds);
            traced.ownBoxes = boxes.size();
            traced.pieces = moving.boxes.size();
        }
        if (moving.near == null) {
            // At its first pass, and after any stop: along its speed as it is now.
            List<BodyBoxes.Box> near = new ArrayList<>();
            List<Moving> nearOwners = new ArrayList<>();
            if (!moving.boxes.isEmpty()) {
                gather(level, container, moving, moving.boxes, movings, seconds, near, nearOwners);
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
                BodyBoxes.Box near = moving.near.get(i);
                obstacles.add(ShipSweep.Obstacle.of(near, owner == null ? STILL : owner.step(near, seconds)));
            }
            Set<Integer> skip = new HashSet<>();
            // A box and an obstacle it touches and parts from, or was stopped against: done with each other, while its other boxes may not be.
            Set<Long> pairs = new HashSet<>();
            for (int round = 0; round < ROUNDS; round++) {
                // Each box by its own middle's speed: a turning ship's parts go their own ways.
                List<Vector3d> steps = new ArrayList<>(boxes.size());
                for (BodyBoxes.Box box : boxes) {
                    steps.add(moving.step(box, seconds));
                }
                Optional<ShipSweep.Hit> found = ShipSweep.firstHit(boxes, steps, obstacles, skip, pairs);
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
                    double point = pointClosing(moving, owner, at, into);
                    if (heldClosing(moving, owner, at, into) <= ShipStops.NOT_CLOSING) {
                        // The point that touches parts from it this step, each going its share (a long ship pivoting off a corner it hit):
                        // this piece is done with it and nothing is held back for it, or the ship would hang on the wall step after step. Its
                        // other pieces may still meet it. At their shares, not full speed: a ship pushing one held to its share at a wall
                        // goes at the same speed, but further this step, so it still closes on it and is slowed below.
                        traced.unchanged++;
                        pairs.add(ShipSweep.pair(hit.box(), hit.obstacle()));
                        continue;
                    }
                    ShipStops.Closing closing = closingAt(at);
                    boolean acted = false;
                    if (closing.along(moving, owner, into) > ShipStops.NOT_CLOSING) {
                        changed |= stop(level, moving, owner, boxes.get(hit.box()), obstacle, at, into, closing, pass, stopped, seconds);
                        // Its speed has changed: the rest of this pass goes by the new one, and the next pass gathers again along it.
                        sweeps.stopped++;
                        sweeps.lastTime = 0.0;
                        acted = true;
                    }
                    boolean turnStopped = false;
                    if (owner == null) {
                        // The turn stop (n1116z-i113-turn-stop): a turn that still drives the touching point into the world's blocks loses
                        // that part of itself, a dead stop with no bounce; what turns it away or along the wall is kept.
                        double turned = pointClosing(moving, null, at, into);
                        Vector3d arm = new Vector3d(at).sub(moving.centre.x, moving.centre.y, moving.centre.z);
                        Matrix3d inverse = moving.inverseInertia();
                        double energyBefore = ShipStops.turnEnergy(moving.spin, inverse);
                        ShipStops.TurnStop turnStop = ShipStops.turnStopBy(moving.spin, arm, into, turned, inverse);
                        Vector3d change = turnStop.change();
                        if (change.lengthSquared() > 0.0) {
                            moving.turn(change);
                            stopped.add(moving);
                            // Another pass only for a change past a creep, as for a stop along a line: several pieces of one face touching
                            // hand a small closing on from one to the next, which ran out of passes and froze the ship (the review of 2026-11-17).
                            // Measured at the ship's reach, not the touching point: a stop on a short arm swings its tips the more
                            // (the second review's re-check).
                            double swing = change.length() * moving.reach();
                            boolean again = swing > ShipStops.SETTLED;
                            changed |= again;
                            acted = true;
                            // Only a stop that changes some block's speed past the crash's gate counts as one for the crash: a
                            // straight hit's leftover from a slight yaw is no turn stop (the second review's re-check).
                            boolean crashes = swing > Config.CRASH_SAFE_SPEED.get();
                            turnStopped |= crashes;
                            sweeps.stopped++;
                            sweeps.lastTime = 0.0;
                            traced.events.add(new SweepTrace.Turned(pass + 1, WORLD, turned, change.x, change.y, change.z, energyBefore,
                                    ShipStops.turnEnergy(moving.spin, inverse), swing, turnStop.weighed(), again, crashes));
                        }
                        if (acted) {
                            // A crash goes by how fast the point that touched closed, its turn included, not the slower middle's.
                            closed(level, moving, point, turnStopped);
                        }
                    }
                    if (acted) {
                        // Still closing where they touch, past a creep (a stop along a wall leaves what slides along it): looked at again.
                        double left = owner == null ? pointClosing(moving, null, at, into) : closing.along(moving, owner, into);
                        changed |= left > ShipStops.SETTLED;
                        if (left <= ShipStops.NOT_CLOSING) {
                            pairs.add(ShipSweep.pair(hit.box(), hit.obstacle()));
                        }
                        continue;
                    }
                    if (owner == null || heldClosing(moving, owner, null, into) <= ShipStops.NOT_CLOSING) {
                        // Another ship, met by a turn alone: left to Sable's contact, as before. Only this piece is done with it.
                        traced.unchanged++;
                        pairs.add(ShipSweep.pair(hit.box(), hit.obstacle()));
                        continue;
                    }
                    // Another ship that goes less far this step than this one (a ship pushed into a wall, held to its share there): slowed
                    // to keep to it, as at a meeting partway, below.
                }
                // Slowed for the step so that, at its end, it is as far into the other as where they meet and a little more: going no
                // further along the way in than the other goes, slowed or not. By the box that met's own step, its turn included (a
                // meeting at once was stopped above, or is with a ship that goes less far this step).
                Vector3d step = steps.get(hit.box());
                double ours = moving.full(boxes.get(hit.box()), seconds).dot(into);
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
     * How fast the ship hitting closes on the one hit (null: the world's blocks) along a way, where they touch at {@code at}: the slower of
     * that point and their middles, so a turn alone never kicks a ship off what it touches.
     */
    private static ShipStops.Closing closingAt(Vector3dc at) {
        return (hitter, hit, way) -> {
            Moving ours = (Moving) hitter;
            Vector3d relative = ours.pointVelocity(at);
            Vector3d straight = new Vector3d(ours.velocity);
            if (hit != null) {
                Moving theirs = (Moving) hit;
                relative.sub(theirs.pointVelocity(at));
                straight.sub(theirs.velocity);
            }
            return ShipSweep.closing(relative, straight, way);
        };
    }

    /**
     * How fast {@code ours} closes on {@code theirs} (null: the world's blocks) along {@code way} this step, each going only its share:
     * at the point {@code at}, both turns included, or by their middles when {@code at} is null.
     */
    private static double heldClosing(Moving ours, @Nullable Moving theirs, @Nullable Vector3dc at, Vector3dc way) {
        double closing = (at == null ? new Vector3d(ours.velocity) : ours.pointVelocity(at)).dot(way) * ours.share;
        if (theirs != null) {
            closing -= (at == null ? new Vector3d(theirs.velocity) : theirs.pointVelocity(at)).dot(way) * theirs.share;
        }
        return closing;
    }

    /**
     * How fast the point {@code at} of {@code ours} closes on {@code theirs} (null: the world's blocks) along {@code way}, both turns
     * included: whether the part that touches goes in or parts.
     */
    private static double pointClosing(Moving ours, @Nullable Moving theirs, Vector3dc at, Vector3dc way) {
        Vector3d relative = ours.pointVelocity(at);
        if (theirs != null) {
            relative.sub(theirs.pointVelocity(at));
        }
        return relative.dot(way);
    }

    /**
     * Stops {@code moving}, touching {@code owner} (null for the world's blocks) at {@code at} and closing along {@code into}, by the stop
     * rules ({@link ShipStops}: shared by mass; a ship pressing one held against its wall meets it as the wall; dead between two walls, or
     * meeting again; ships squeezed together move together), asking the addons ({@link ShipHitEvent}) when the rules let them choose.
     * The ships whose speed changed go in {@code changed}. Whether the sweep should look again: a speed changed past a creep, or a ship was
     * made fast enough to need sweeping.
     */
    private static boolean stop(ServerLevel level, Moving moving, @Nullable Moving owner, BodyBoxes.Box box, ShipSweep.Obstacle obstacle, Vector3dc at,
                                Vector3dc into, ShipStops.Closing closing, int pass, Set<Moving> changed, double seconds) {
        // Only the two groups can change: the stop, a join of the two, and confining them.
        Map<Moving, Vector3d> before = new java.util.IdentityHashMap<>();
        for (ShipStops.Body member : moving.groupMembers()) {
            before.put((Moving) member, new Vector3d(member.velocity));
        }
        if (owner != null) {
            for (ShipStops.Body member : owner.groupMembers()) {
                before.put((Moving) member, new Vector3d(member.velocity));
            }
        }
        ShipStops.Stop stop = ShipStops.plan(moving, owner, into, closing);
        if (stop == null) {
            return false;
        }
        Moving hitter = (Moving) stop.hitter;
        Moving hit = (Moving) stop.hit;
        if (stop.asked() && stop.closing >= ShipHitEvent.LEAST_CLOSING) {
            ShipHitEvent event = ask(new ShipHitEvent(level, hitter.ship.getUniqueId(), hit == null ? null : hit.ship.getUniqueId(), vec(at), vec(stop.way),
                    stop.closing, hitter.groupMass(), stop.fixed ? Double.POSITIVE_INFINITY : hit.groupMass(), stop.share));
            if (event != null) {
                if (stop.shareable()) {
                    stop.share = event.getShare();
                }
                stop.bounce = event.getBounce();
            }
        }
        ShipStops.apply(stop);
        if (stop.closes()) {
            closed(level, hitter, stop.closing, false);
            if (hit != null) {
                closed(level, hit, stop.closing, false);
            }
        }
        boolean again = false;
        for (Moving any : before.keySet()) {
            Vector3d was = before.get(any);
            double change = any.velocity.distance(was);
            if (change > ShipStops.NOT_CLOSING) {
                changed.add(any);
            }
            again |= change > ShipStops.SETTLED || (!fast(any, was, seconds) && fast(any, seconds));
        }
        String against = hit == null ? WORLD : name(hit.ship) + (stop.sandwich ? " (both held, squeezed)" : stop.fixed ? " (held)" : "");
        hitter.traced(level).events.add(new SweepTrace.Stopped(pass + 1, against, stop.closing, hitter.velocity.distance(before.get(hitter))));
        if (hit != null && hit.velocity.distance(before.get(hit)) > ShipStops.NOT_CLOSING) {
            hit.traced(level).events.add(new SweepTrace.Pushed(pass + 1, name(hitter.ship) + (stop.squeezed > 0.0 ? ", squeezed against its wall" : ""),
                    hit.velocity.distance(before.get(hit))));
        }
        double bounce = stop.bounceable() ? stop.bounce : 0.0;
        String label = (hitter == moving ? "stopped against " + against : "pressed " + name(moving.ship) + " into its wall: " + name(hitter.ship) + " stopped")
                + String.format(Locale.ROOT, ", closing %.1f", stop.closing) + (bounce > 0.0 ? String.format(Locale.ROOT, ", bounce %.2f", bounce) : "")
                + (hitter.groupSize() > 1 ? ", moving with " + (hitter.groupSize() - 1) + " more" : "");
        sight(level, moving, box, 0.0, new Vector3d(), obstacle, at, into, label);
        return again;
    }

    /** Keeps the fastest {@code moving} closed on what it was stopped against this tick. */
    private static void closed(ServerLevel level, Moving moving, double closing, boolean turn) {
        long now = level.getGameTime();
        double[] kept = CLOSED.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).computeIfAbsent(moving.ship.getUniqueId(), id -> new double[] {now, 0.0, 0.0});
        if (kept[0] != now) {
            kept[0] = now;
            kept[1] = 0.0;
            kept[2] = 0.0;
        }
        kept[1] = Math.max(kept[1], closing);
        if (turn) {
            kept[2] = 1.0;
        }
    }

    /**
     * Whether a stop {@link #closedThisTick} counts was a turn stop. That changes each block's speed its own way, so the far end of a spun
     * ship loses speed toward what it never reached: the crash then still asks that each block touched what it met (i150).
     */
    public static boolean turnStoppedThisTick(ServerSubLevel ship) {
        Map<UUID, double[]> ships = CLOSED.get(ship.getLevel());
        double[] kept = ships == null ? null : ships.get(ship.getUniqueId());
        return kept != null && ship.getLevel().getGameTime() - (long) kept[0] <= 1 && kept[2] > 0.0;
    }

    /**
     * How fast {@code ship} closed on what the sweep stopped it against this tick or the last, in blocks a second, or NaN if it stopped none.
     * A crash goes by this rather than the change of speed: a bounce changes it by more, but the hit was no harder.
     */
    public static double closedThisTick(ServerSubLevel ship) {
        Map<UUID, double[]> ships = CLOSED.get(ship.getLevel());
        double[] kept = ships == null ? null : ships.get(ship.getUniqueId());
        return kept == null || ship.getLevel().getGameTime() - (long) kept[0] > 1 ? Double.NaN : kept[1];
    }

    /** Asks the addons about a hit; null if a handler threw, and the hit stays a dead stop shared by mass. */
    @Nullable
    private static ShipHitEvent ask(ShipHitEvent event) {
        return ShipEvents.ask(event, "the hit stays a dead stop shared by mass");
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
    private static void gather(ServerLevel level, SubLevelContainer container, Moving moving, List<BodyBoxes.Box> boxes, Map<UUID, Moving> movings,
                               double seconds, List<BodyBoxes.Box> obstacles, List<Moving> owners) {
        List<AABB> reaches = new ArrayList<>();
        AABB all = null;
        for (BodyBoxes.Box box : boxes) {
            // Each box along its own step at full speed, its turn included, and the most a piece's corner strays from its middle's path.
            Vector3d step = moving.full(box, seconds);
            AABB reach = box.bounds().expandTowards(step.x, step.y, step.z).inflate(MARGIN + Math.min(SPIN_TOLERANCE, moving.turning() * seconds));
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
            fastest = Math.max(fastest, any.velocity.length() + any.turning());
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
                AABB where = reach.expandTowards(-theirStep.x, -theirStep.y, -theirStep.z).inflate(theirs.turning() * seconds);
                collect(level, inPlot(theirPose, where), theirSeen, pos -> container.getPlot(new ChunkPos(pos)) == plot, theirCubes, theirParts);
            }
            List<BodyBoxes.Box> theirBoxes = new ArrayList<>();
            for (AABB part : ShipShape.boxes(theirCubes, theirParts)) {
                theirBoxes.add(BoxCollision.onShip(theirPose, part));
            }
            // A turning ship's parts are cut as its own boxes are, each swept along its own middle's step.
            for (BodyBoxes.Box piece : theirs.pieces(theirBoxes, seconds)) {
                obstacles.add(piece);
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
        for (Map<LevelAccessor, ? extends Map<UUID, ?>> all : List.of(SHAPES, SWEEPS, GIVE_BACK, TRACES, SIGHTS, CLOSED)) {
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
        CLOSED.remove(event.getLevel());
    }
}
