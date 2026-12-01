package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipKeeper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Station Anchors holding their stations still (Station Anchor A2, the owner's answers of 2026-11-05): a step of the ship layer
 * ({@code ship/motion/ShipLayer}), after everything that pushes a ship. After each physics step, a station whose Anchor holds
 * ({@link StationAnchorBlockEntity#holds}) has its speeds taken away, paid for from the Anchor's reserve by the energy of the motion
 * ({@link AnchorRules}). A reserve that can't pay for all of it pays what it has, and the station keeps the speed of the energy left:
 * it is pushed by what the reserve couldn't pay, and with the reserve empty it drifts until the Anchor has charge again. Server only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class AnchorHold {
    private record LetGo(UUID anchor, UUID ship) {}

    private static final class Loaded {
        final Set<StationAnchorBlockEntity> anchors = ConcurrentHashMap.newKeySet();
        long tick = Long.MIN_VALUE;
        Map<UUID, List<StationAnchorBlockEntity>> byShip = Map.of();
        /**
         * Anchors that said they let go as their block went, each with the station it held, so a copy of that Anchor set down in the
         * world doesn't say it again. By the Anchor's own id: another Anchor of the same station still says its own.
         */
        final Set<LetGo> letGo = ConcurrentHashMap.newKeySet();
        /** The part of a Forge Energy unit each station's stops have cost and not yet been paid: a steady push adds up. */
        final Map<UUID, Double> owed = new ConcurrentHashMap<>();
        /** Each station's stops its Anchors paid for, for {@code debug anchor}: kept while the level is loaded, never saved. */
        final Map<UUID, Stops> stops = new ConcurrentHashMap<>();
        /**
         * Each held station's place, where its Anchors put it back to after a hit: its pose when first held, so the place of every block
         * is kept whatever is built on it or docked to it later. Kept while the level is loaded, never saved, so a station loaded again is
         * held where it loaded (the owner's answer of 2026-11-29, {@code n1128o-anchor-put-back}).
         */
        final Map<UUID, dev.ryanhcode.sable.companion.math.Pose3d> places = new ConcurrentHashMap<>();
        /** The way back each station was sent last step, linear and turning: never paid for until the next step's stop, so taken off again if no stop comes. */
        final Map<UUID, Vector3d[]> sentBack = new ConcurrentHashMap<>();
        /** The last tick each station's stop near a black hole was paid only in part: its Anchors are losing to the pull. */
        final Map<UUID, Long> shortNear = new ConcurrentHashMap<>();
        /** Each station's last fall toward a black hole the cap cut after a stop paid in part, for {@code debug anchor} alone: kept while the level is loaded, never saved. */
        final Map<UUID, ShortFall> lastFall = new ConcurrentHashMap<>();
    }

    /**
     * A station's last fall toward a black hole the cap cut after a stop paid in part (n1129i-debug-anchor-short-fall): the game tick, its speed toward
     * the black hole as kept and as the cap left it, which black hole and its centre, how far out, and how far its kept place was off it
     * then (NaN with no place kept).
     */
    private record ShortFall(long tick, double fall, double cut, String hole, net.minecraft.world.phys.Vec3 centre, double distance, double placeOff) {
    }

    /** A station's last stop paid for, and every step's payment in the last second. */
    private static final class Stops {
        long lastTick = Long.MIN_VALUE;
        long lastCost;
        long lastPaid;
        /** The last step whose stop was paid only in part: its Anchors ran short. */
        long shortTick = Long.MIN_VALUE;
        final java.util.ArrayDeque<long[]> recent = new java.util.ArrayDeque<>();

        void note(long tick, long cost, long paid) {
            if (cost > 0) {
                lastTick = tick;
                lastCost = cost;
                lastPaid = paid;
                if (paid < cost) {
                    shortTick = tick;
                }
            }
            if (paid > 0) {
                recent.addLast(new long[] {tick, paid});
            }
            forget(tick);
        }

        void forget(long now) {
            while (!recent.isEmpty() && recent.peekFirst()[0] <= now - 20) {
                recent.pollFirst();
            }
        }
    }

    /**
     * Nearer its place than this, blocks, a station is at it: no way back is set and it is let rest. Further out the float grid Sable keeps
     * a ship's place on is coarser, and a station resting off its place by less than a step of it is at its place too
     * ({@link com.voidreclaimer.ship.motion.ShipKinematics#roundingStep}): 0.0625 a step at 620,000 blocks out, where a block built on a held
     * station left it two hundredths off for good and a finer tolerance chased that for ever, paying a stop each step.
     */
    static final double AT_PLACE = 0.005;
    /** Turned back nearer than this, radians, a station is at its place's turn. */
    static final double AT_TURN = 1.0E-4;
    /** The slowest a station is sent back, blocks a second: slower, the physics lets it sleep short of its place (ShipKeeper.SLOW_LINEAR). */
    static final double LEAST_BACK = 0.25;
    /** The slowest a station is turned back, radians a second (ShipKeeper.SLOW_ANGULAR). */
    static final double LEAST_TURN_BACK = 0.25;
    /** The fastest a station is sent back, blocks a second: gently, and never at a speed its reserve could not stop. */
    static final double MOST_BACK = 2.0;
    /** The fastest a station is turned back, radians a second. */
    static final double MOST_TURN_BACK = 0.5;
    /** Further than this from its place, blocks, a held station was moved on purpose (a jump, a teleport): it is held where it is now. */
    static final double PLACE_LOST = 8.0;
    /** Turned further than this from its place, radians, the same. */
    static final double TURN_LOST = Math.toRadians(30.0);

    private static final Map<LevelAccessor, Loaded> LEVELS = new ConcurrentHashMap<>();

    private AnchorHold() {}

    /** An Anchor came into its level on the server: placed, or its chunk loaded. */
    static void add(StationAnchorBlockEntity anchor) {
        if (anchor.getLevel() instanceof ServerLevel level) {
            Loaded loaded = LEVELS.computeIfAbsent(level, key -> new Loaded());
            loaded.anchors.add(anchor);
            loaded.tick = Long.MIN_VALUE;
        }
    }

    /** An Anchor left: broken, or its chunk unloaded. */
    static void remove(StationAnchorBlockEntity anchor) {
        Loaded loaded = anchor.getLevel() == null ? null : LEVELS.get(anchor.getLevel());
        if (loaded != null) {
            loaded.anchors.remove(anchor);
            loaded.tick = Long.MIN_VALUE;
        }
    }

    /** The block of the Anchor {@code anchor} went while it held {@code ship}, and it has said so. */
    static void letGoTold(ServerLevel level, UUID anchor, UUID ship) {
        LEVELS.computeIfAbsent(level, key -> new Loaded()).letGo.add(new LetGo(anchor, ship));
    }

    /** Whether the Anchor {@code anchor} already said it let {@code ship} go as its block went; asked once, by its copy that would say it again. */
    static boolean toldLetGo(ServerLevel level, UUID anchor, UUID ship) {
        Loaded loaded = LEVELS.get(level);
        return loaded != null && loaded.letGo.remove(new LetGo(anchor, ship));
    }

    /** Whether the Anchor {@code anchor} already said it let {@code ship} go as its block went, without asking ({@link #toldLetGo} asks once). */
    static boolean letGoSaid(ServerLevel level, UUID anchor, UUID ship) {
        Loaded loaded = LEVELS.get(level);
        return loaded != null && loaded.letGo.contains(new LetGo(anchor, ship));
    }

    /** The Anchor {@code anchor} takes hold anew: what it said as a block of the same id went no longer counts. */
    static void forgetLetGo(ServerLevel level, UUID anchor) {
        Loaded loaded = LEVELS.get(level);
        if (loaded != null && !loaded.letGo.isEmpty()) {
            loaded.letGo.removeIf(told -> told.anchor().equals(anchor));
        }
    }

    /**
     * Called when the mod is constructed: Sable says which stations are removed for good (a black hole's edge takes one whole), and
     * which only unload. Sable unloads a station's plot, and so its Anchors' block entities, only as it removes the station itself
     * ({@code SubLevelContainer.removeSubLevel}, after it tells its observers), so an Anchor's chunk never unloads while its station stays.
     * A station that only unloads keeps its hold, as through a restart: its Anchors go with it and hold it again as it loads (known issue L96).
     */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        if (reason == SubLevelRemovalReason.REMOVED && ship instanceof ServerSubLevel station) {
                            takenWhole(server, station);
                        }
                    }
                });
            }
        });
    }

    /**
     * {@code ship} is being removed for good, whole, with its blocks still aboard: every Anchor aboard that holds it lets go. Asked while
     * Sable still has the station and its plot, before its Anchors unload with it and could no longer say so.
     */
    static void takenWhole(ServerLevel level, ServerSubLevel ship) {
        for (StationAnchorBlockEntity anchor : aboard(level, ship)) {
            anchor.letGoTaken(level, ship.getUniqueId());
        }
    }

    /** The Anchors aboard {@code ship}, in the order of their places, so the same one pays first every step. */
    private static List<StationAnchorBlockEntity> aboard(ServerLevel level, ServerSubLevel ship) {
        Loaded loaded = LEVELS.get(level);
        if (loaded == null || loaded.anchors.isEmpty()) {
            return List.of();
        }
        long now = level.getGameTime();
        if (loaded.tick != now) {
            Map<UUID, List<StationAnchorBlockEntity>> byShip = new HashMap<>();
            for (StationAnchorBlockEntity anchor : loaded.anchors) {
                ServerSubLevel on = anchor.isRemoved() ? null : Ships.shipAt(level, anchor.getBlockPos());
                if (on != null) {
                    byShip.computeIfAbsent(on.getUniqueId(), id -> new ArrayList<>()).add(anchor);
                }
            }
            byShip.values().forEach(list -> list.sort(Comparator.comparing(StationAnchorBlockEntity::getBlockPos)));
            loaded.byShip = byShip;
            loaded.tick = now;
        }
        return loaded.byShip.getOrDefault(ship.getUniqueId(), List.of());
    }

    /**
     * Whether {@code ship} is one an Anchor aboard may hold: any station (the owner's second answers of 2026-11-12), whichever
     * heart assembled it, an Anchor or a Station Core, and whether or not that heart is still aboard. Every Anchor aboard holds
     * it. A ship that is no station, one built with a Helm, is no Anchor's to hold.
     */
    static boolean anchored(ServerSubLevel ship) {
        return StationAssembly.isStation(ship);
    }

    /**
     * Whether {@code anchor} speaks for {@code ship}, for what is the station's and not one Anchor's (its hold losing to a black hole's
     * pull): the first Anchor aboard that is switched on, in the order they pay, whatever its reserve, so the one that speaks does not
     * change as a trickle of charge comes and goes.
     */
    static boolean speaksFor(ServerLevel level, ServerSubLevel ship, StationAnchorBlockEntity anchor) {
        for (StationAnchorBlockEntity aboard : aboard(level, ship)) {
            if (aboard.holdSwitch()) {
                return aboard == anchor;
            }
        }
        return false;
    }

    /**
     * How many Anchors hold {@code ship} right now, and the place of {@code anchor} among them (from 0, -1 when it does not hold):
     * they share one upkeep ({@link AnchorRules#share}).
     */
    static int[] holders(ServerLevel level, ServerSubLevel ship, StationAnchorBlockEntity anchor) {
        int count = 0;
        int place = -1;
        for (StationAnchorBlockEntity aboard : aboard(level, ship)) {
            if (aboard.holds()) {
                if (aboard == anchor) {
                    place = count;
                }
                count++;
            }
        }
        return new int[] {count, place};
    }

    /** Whether an Anchor aboard {@code ship} holds it this step: what a push gives it is taken off again ({@code ship/MagClampPull}). */
    public static boolean holdsNow(ServerLevel level, ServerSubLevel ship) {
        for (StationAnchorBlockEntity anchor : aboard(level, ship)) {
            if (anchor.holds()) {
                return true;
            }
        }
        return false;
    }

    /** One physics step for {@code ship} (from {@code ShipLayer}, after every push and before the speed limit). */
    public static void hold(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle) {
        List<StationAnchorBlockEntity> anchors = aboard(level, ship);
        Loaded loaded = LEVELS.get(level);
        if (anchors.isEmpty() || ship.getMassTracker() == null) {
            // Its Anchors are gone: the place goes with them, and the way back last sent, which no stop will pay for now, is taken off.
            if (loaded != null) {
                letGoOfPlace(loaded, ship, handle);
            }
            return;
        }
        boolean holding = anchors.stream().anyMatch(StationAnchorBlockEntity::holds);
        if (!holding) {
            letGoOfPlace(loaded, ship, handle);
        }
        Vector3d speed = handle.getLinearVelocity(new Vector3d());
        Vector3d turning = handle.getAngularVelocity(new Vector3d());
        // A station whose centre of mass Sable has not worked out yet is stopped as before, and only not put back.
        Vector3d[] back = holding && ship.getMassTracker().getCenterOfMass() != null ? wayBack(loaded, ship) : null;
        if (speed.lengthSquared() == 0.0 && turning.lengthSquared() == 0.0 && back == null) {
            // At rest with nothing to send: a way back sent before is no longer on it (it arrived, or the physics stopped it).
            loaded.sentBack.remove(ship.getUniqueId());
            return;
        }
        // Sable reports turning about the world's axes; the mass tracker's inertia is in the ship's own frame.
        Vector3d own = new Quaterniond(Ships.orientation(ship)).conjugate().transform(new Vector3d(turning));
        Matrix3d inertia = new Matrix3d(ship.getMassTracker().getInverseInertiaTensor()).invert();
        double energy = AnchorRules.energy(ship.getMassTracker().getMass(), speed, own, inertia);
        // Each step's cost is rounded down, and what the rounding dropped is carried to the next: a steady push is not held for nothing.
        double exact = AnchorRules.exactCost(energy, Config.ANCHOR_FE_PER_ENERGY.get()) + loaded.owed.getOrDefault(ship.getUniqueId(), 0.0);
        long cost = AnchorRules.whole(exact);
        boolean held = false;
        long paid = 0;
        for (StationAnchorBlockEntity anchor : anchors) {
            if (anchor.holds()) {
                anchor.tell(level);
                // A listener may have switched it to drift or broken it.
                if (anchor.holds()) {
                    held = true;
                    paid += anchor.pay(cost - paid);
                }
            }
        }
        if (!held || !handle.isValid()) {
            loaded.owed.remove(ship.getUniqueId());
            // A listener let it go this step: the way back sent last step is not left on it.
            letGoOfPlace(loaded, ship, handle);
            return;
        }
        loaded.stops.computeIfAbsent(ship.getUniqueId(), id -> new Stops()).note(level.getGameTime(), cost, paid);
        double left = AnchorRules.left(cost, paid);
        if (left == 0.0 && exact - cost > 0.0) {
            loaded.owed.put(ship.getUniqueId(), exact - cost);
        } else {
            loaded.owed.remove(ship.getUniqueId());
        }
        if (left == 0.0 && back != null) {
            // Stopped, and sent back toward its place: the next step's stop pays for that motion, as for any other. The keeper is told it
            // was stopped on purpose, or it would give the station its old speeds back on top of the way back.
            handle.addLinearAndAngularVelocity(speed.negate().add(back[0]), turning.negate().add(back[1]));
            loaded.sentBack.put(ship.getUniqueId(), back);
            ShipKeeper.letRest(ship, true, true);
            return;
        }
        // Paid in part, or at its place: what is left of the way back last sent is not the station's own speed and goes in full.
        Vector3d[] last = loaded.sentBack.remove(ship.getUniqueId());
        if (last != null && left > 0.0) {
            Vector3d keptSpeed = shortFall(level, loaded, ship, new Vector3d(speed).sub(last[0]).mul(left));
            Vector3d keptTurning = new Vector3d(turning).sub(last[1]).mul(left);
            handle.addLinearAndAngularVelocity(keptSpeed.sub(speed), keptTurning.sub(turning));
            return;
        }
        if (left > 0.0) {
            // Paid in part: it keeps a share of its speed, but falls toward a black hole no faster than a slow drift.
            Vector3d keptSpeed = shortFall(level, loaded, ship, new Vector3d(speed).mul(left));
            handle.addLinearAndAngularVelocity(keptSpeed.sub(speed), turning.mul(left - 1.0));
            return;
        }
        handle.addLinearAndAngularVelocity(speed.mul(left - 1.0), turning.mul(left - 1.0));
        // Stopped on purpose: the keeper would otherwise give a slow, steady station its speeds back.
        ShipKeeper.letRest(ship, true, true);
    }

    /**
     * {@code kept}, the speed a stop paid in part leaves {@code ship}, with its fall toward the black hole whose pull reaches it, if one
     * does, cut to {@code station.anchorShortFallSpeed} ({@link AnchorRules#capFall}). A station whose fall it cut takes its place where it
     * is now: charged again, it is held there, not put back to where its Anchor began to run short.
     */
    private static Vector3d shortFall(ServerLevel level, Loaded loaded, ServerSubLevel ship, Vector3d kept) {
        Vector3d middle = ship.logicalPose().position();
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = com.voidreclaimer.blackhole.BlackHolePull.nearest(level, middle.x, middle.z);
        if (hole == null) {
            return kept;
        }
        Vector3d toward = new Vector3d(hole.centre().x - middle.x, hole.centre().y - middle.y, hole.centre().z - middle.z);
        double distance = toward.length();
        if (distance == 0.0 || distance > hole.reach()) {
            return kept;
        }
        if (kept.dot(toward) > 0.0) {
            // Drifting in, not pushed outward or along by something else: this hold is losing to the pull.
            loaded.shortNear.put(ship.getUniqueId(), level.getGameTime());
        }
        toward.div(distance);
        Vector3d capped = AnchorRules.capFall(kept, toward, Config.ANCHOR_SHORT_FALL_SPEED.get());
        if (capped.dot(toward) < kept.dot(toward)) {
            // For debug anchor alone: how fast it fell in, what the cap left of that, and how far its kept place was off it then.
            dev.ryanhcode.sable.companion.math.Pose3d place = loaded.places.get(ship.getUniqueId());
            double off = place == null ? Double.NaN : new Vector3d(place.position()).distance(middle);
            loaded.lastFall.put(ship.getUniqueId(), new ShortFall(level.getGameTime(), kept.dot(toward), capped.dot(toward), hole.kindId().toString(),
                    hole.centre(), distance, off));
            loaded.places.put(ship.getUniqueId(), new dev.ryanhcode.sable.companion.math.Pose3d(ship.logicalPose()));
        }
        return capped;
    }

    /**
     * The speed and the turning, in blocks and radians a second about the world's axes, that take {@code ship} back toward the place its
     * Anchors hold it at, a share of the way left each physics step (all but about a hundredth of it in {@code station.anchorPutBackSeconds}
     * at a step a tick), never slower than the physics lets a body sleep at nor faster than {@link #MOST_BACK}, and never more than the way
     * left in a step; or null when it is at its place, when putting back is switched off, or on the step its place is taken. The place is the
     * station's pose when an Anchor first held it this time: its centre of mass is sent to where that pose puts it now, so a block built or
     * docked since moves nothing. Further off than {@link #PLACE_LOST} or {@link #TURN_LOST}, it was moved on purpose (a jump, a teleport)
     * and is held where it is. Called only while an Anchor aboard holds it. A hit station was stopped a physics step after the hit and stayed
     * where that step left it (known issue L94; the owner's answer of 2026-11-29, {@code n1128o-anchor-put-back}: put it back gently,
     * paid like a stop).
     */
    private static Vector3d[] wayBack(Loaded loaded, ServerSubLevel ship) {
        UUID id = ship.getUniqueId();
        double seconds = Config.ANCHOR_PUT_BACK_SECONDS.get();
        if (seconds <= 0.0) {
            loaded.places.remove(id);
            return null;
        }
        dev.ryanhcode.sable.companion.math.Pose3dc now = ship.logicalPose();
        org.joml.Vector3dc mass = ship.getMassTracker().getCenterOfMass();
        net.minecraft.world.phys.Vec3 local = new net.minecraft.world.phys.Vec3(mass.x(), mass.y(), mass.z());
        dev.ryanhcode.sable.companion.math.Pose3d place = loaded.places.get(id);
        if (place == null) {
            loaded.places.put(id, new dev.ryanhcode.sable.companion.math.Pose3d(now));
            return null;
        }
        Back back = back(place, now, local, seconds);
        if (back.lost()) {
            loaded.places.put(id, new dev.ryanhcode.sable.companion.math.Pose3d(now));
            return null;
        }
        if (back.there()) {
            return null;
        }
        return new Vector3d[] {back.move(), back.spin()};
    }

    /**
     * How far a station whose centre of mass is {@code local} in its own frame, at pose {@code now}, is off its {@code place}, and the
     * step back that would take it there ({@link #wayBack}, which this changes nothing for): its centre of mass {@code target} at its place,
     * {@code distance} blocks and {@code angle} radians off it, {@code near} the distance within which it is at its place (Sable's float grid
     * far out), whether it is {@code there} (within {@code near} and {@link #AT_TURN}) or was moved on purpose ({@code lost}: past
     * {@link #PLACE_LOST} or {@link #TURN_LOST}), and the speed and turning, blocks and radians a second, of the step back.
     */
    record Back(net.minecraft.world.phys.Vec3 target, double distance, double angle, double near, boolean lost, boolean there, Vector3d move, Vector3d spin) {}

    /** {@link Back} for a station at {@code now} held at {@code place}, put back over about {@code seconds}: reads only. */
    static Back back(dev.ryanhcode.sable.companion.math.Pose3dc place, dev.ryanhcode.sable.companion.math.Pose3dc now, net.minecraft.world.phys.Vec3 local,
            double seconds) {
        net.minecraft.world.phys.Vec3 target = place.transformPosition(local);
        net.minecraft.world.phys.Vec3 middle = now.transformPosition(local);
        Vector3d offset = new Vector3d(target.x - middle.x, target.y - middle.y, target.z - middle.z);
        Quaterniond diff = new Quaterniond(place.orientation()).mul(new Quaterniond(now.orientation()).conjugate());
        if (diff.w < 0.0) {
            diff.set(-diff.x, -diff.y, -diff.z, -diff.w);
        }
        Vector3d axis = new Vector3d(diff.x, diff.y, diff.z);
        double angle = 2.0 * Math.atan2(axis.length(), diff.w);
        double distance = offset.length();
        double near = Math.max(AT_PLACE, com.voidreclaimer.ship.motion.ShipKinematics.roundingStep(middle));
        boolean lost = distance > PLACE_LOST || angle > TURN_LOST;
        boolean there = distance < near && angle < AT_TURN;
        if (lost || there) {
            return new Back(target, distance, angle, near, lost, there, new Vector3d(), new Vector3d());
        }
        // A share of the way each step, so a hit is undone smoothly and nothing is overshot: a fifth of it a tick for a second.
        double rate = Math.min(20.0, 4.0 / seconds);
        double linear = distance < near ? 0.0 : Math.min(Math.min(Math.max(distance * rate, LEAST_BACK), MOST_BACK), distance * 20.0);
        double turnRate = angle < AT_TURN || axis.lengthSquared() < 1.0E-18 ? 0.0
                : Math.min(Math.min(Math.max(angle * rate, LEAST_TURN_BACK), MOST_TURN_BACK), angle * 20.0);
        Vector3d move = linear == 0.0 ? new Vector3d() : offset.normalize().mul(linear);
        Vector3d spin = turnRate == 0.0 ? new Vector3d() : axis.normalize().mul(turnRate);
        return new Back(target, distance, angle, near, false, false, move, spin);
    }

    /** No Anchor holds {@code ship} any more: its place is forgotten, and the way back last sent, which no stop will pay for, is taken off. */
    private static void letGoOfPlace(Loaded loaded, ServerSubLevel ship, RigidBodyHandle handle) {
        loaded.places.remove(ship.getUniqueId());
        Vector3d[] last = loaded.sentBack.remove(ship.getUniqueId());
        if (last != null && handle.isValid()) {
            handle.addLinearAndAngularVelocity(new Vector3d(last[0]).negate(), new Vector3d(last[1]).negate());
        }
    }


    /**
     * Whether {@code ship}'s Anchors are losing to a black hole's pull: a stop of the last second (20 ticks), in a black hole's reach, was
     * paid only in part, so the station drifts in (black holes Phase 5, bh5-anchor-losing-warning).
     */
    public static boolean losingToPull(ServerLevel level, ServerSubLevel ship) {
        Loaded loaded = LEVELS.get(level);
        Long at = loaded == null ? null : loaded.shortNear.get(ship.getUniqueId());
        if (at == null) {
            return false;
        }
        if (level.getGameTime() - at >= 20) {
            loaded.shortNear.remove(ship.getUniqueId(), at);
            return false;
        }
        return true;
    }

    /**
     * What {@code ship}'s Anchors paid for stops over the last second (20 ticks), in Forge Energy: what holding it has cost beyond the
     * upkeep of late, a black hole's pull or a steady push. 0 for a ship no Anchor has stopped.
     */
    public static long paidForStops(ServerLevel level, ServerSubLevel ship) {
        Loaded loaded = LEVELS.get(level);
        Stops stops = loaded == null ? null : loaded.stops.get(ship.getUniqueId());
        if (stops == null) {
            return 0;
        }
        stops.forget(level.getGameTime());
        long paid = 0;
        for (long[] step : stops.recent) {
            paid += step[1];
        }
        return paid;
    }

    /**
     * Whether every stop {@code ship}'s Anchors made over the last second (20 ticks) was paid in full: false once one ran short, until a
     * second has gone by since. True for a ship no Anchor has stopped. A station counts as held round a black hole only while this holds
     * (the owner's answer n1129d-bh5-held-partial).
     */
    public static boolean paidInFull(ServerLevel level, ServerSubLevel ship) {
        Loaded loaded = LEVELS.get(level);
        Stops stops = loaded == null ? null : loaded.stops.get(ship.getUniqueId());
        return stops == null || stops.shortTick == Long.MIN_VALUE || stops.shortTick <= level.getGameTime() - 20;
    }

    /**
     * For {@code debug anchor}: {@code ship}'s last stop its Anchors paid for and how long ago, what they paid for stops in the last
     * second (20 ticks), and the part of a unit still owed.
     */
    public static List<String> stopLines(ServerLevel level, ServerSubLevel ship) {
        Loaded loaded = LEVELS.get(level);
        Stops stops = loaded == null ? null : loaded.stops.get(ship.getUniqueId());
        long now = level.getGameTime();
        List<String> lines = new ArrayList<>();
        if (stops == null || stops.lastTick == Long.MIN_VALUE) {
            lines.add("Last stop: none paid for since the level loaded");
        } else {
            lines.add(String.format(java.util.Locale.ROOT, "Last stop: %d FE, %d paid, %d ticks ago", stops.lastCost, stops.lastPaid, now - stops.lastTick));
        }
        long paid = 0;
        int steps = 0;
        if (stops != null) {
            stops.forget(now);
            for (long[] step : stops.recent) {
                paid += step[1];
                steps++;
            }
        }
        lines.add(String.format(java.util.Locale.ROOT, "Paid for stops in the last second: %d FE in %d steps; owed %.3f FE", paid, steps,
                loaded == null ? 0.0 : loaded.owed.getOrDefault(ship.getUniqueId(), 0.0)));
        return lines;
    }

    /**
     * For {@code debug anchor}: {@code ship}'s last fall toward a black hole the cap cut after a stop paid in part, as
     * {@link AnchorRules#shortFallWords} says it (n1129i-debug-anchor-short-fall), or that none was cut since the level loaded. Reads only.
     */
    public static String shortFallLine(ServerLevel level, ServerSubLevel ship) {
        Loaded loaded = LEVELS.get(level);
        ShortFall fall = loaded == null ? null : loaded.lastFall.get(ship.getUniqueId());
        double cap = Config.ANCHOR_SHORT_FALL_SPEED.get();
        return fall == null ? AnchorRules.noShortFallWords(cap)
                : AnchorRules.shortFallWords(level.getGameTime() - fall.tick(), fall.fall(), fall.cut(), cap, fall.hole(), fall.centre().x, fall.centre().y,
                        fall.centre().z, fall.distance(), fall.placeOff());
    }

    /**
     * For {@code debug anchor}: the place its Anchors hold {@code ship} at and put it back to after a hit, how far and how much turned it is
     * off it beside the tolerance it counts as there within, the step back it would take now, and the way back sent last step
     * (n1128t-debug-anchor-place, the T14's idea). Reads only: the place is taken and reset by {@link #wayBack} alone.
     */
    public static List<String> placeLines(ServerLevel level, ServerSubLevel ship) {
        List<String> lines = new ArrayList<>();
        double seconds = Config.ANCHOR_PUT_BACK_SECONDS.get();
        Loaded loaded = LEVELS.get(level);
        dev.ryanhcode.sable.companion.math.Pose3d place = loaded == null ? null : loaded.places.get(ship.getUniqueId());
        if (seconds <= 0.0) {
            lines.add("Kept place: none, putting back is off (station.anchorPutBackSeconds 0)");
        } else if (place == null) {
            lines.add("Kept place: none yet (taken at the next step an Anchor holds it)");
        } else {
            org.joml.Vector3dc mass = ship.getMassTracker().getCenterOfMass();
            Back back = back(place, ship.logicalPose(), new net.minecraft.world.phys.Vec3(mass.x(), mass.y(), mass.z()), seconds);
            lines.add(String.format(java.util.Locale.ROOT, "Kept place: its centre of mass at %.3f %.3f %.3f; off it %.4f blocks and %.4f degrees (there within %.4f blocks and %.4f degrees)",
                    back.target().x, back.target().y, back.target().z, back.distance(), Math.toDegrees(back.angle()), back.near(), Math.toDegrees(AT_TURN)));
            if (back.lost()) {
                lines.add(String.format(java.util.Locale.ROOT, "  past %.0f blocks or %.0f degrees: moved on purpose, so held where it is from the next step",
                        PLACE_LOST, Math.toDegrees(TURN_LOST)));
            } else if (back.there()) {
                lines.add("  at its place: no step back");
            } else {
                lines.add(String.format(java.util.Locale.ROOT, "  the step back: %.3f b/s (%.3f, %.3f, %.3f), turning %.4f rad/s",
                        back.move().length(), back.move().x, back.move().y, back.move().z, back.spin().length()));
            }
        }
        Vector3d[] sent = loaded == null ? null : loaded.sentBack.get(ship.getUniqueId());
        lines.add(sent == null ? "Way back sent last step: none"
                : String.format(java.util.Locale.ROOT, "Way back sent last step: %.3f b/s, turning %.4f rad/s", sent[0].length(), sent[1].length()));
        return lines;
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
