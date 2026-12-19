package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The Mag Clamp's pull (`docs/design/ships-and-stations.md`, "Mag Clamp", part 2), a step of the ship layer ({@code ship/motion/ShipLayer}):
 * a clamp that is on, holds nothing and has another ship's solid block in front of its face within reach ({@link MagClampBlockEntity#aim})
 * pulls the two together, gently, until they touch and it locks. Once a physics step, before the layer walks its ships, {@link #plan} works
 * out each pair's impulse from how fast the two close ({@link MagClampPullMath#impulse}); then as the layer steps each ship, {@link #pull}
 * gives it its part, so each ship is pushed in its own place in the layer's order, before a Station Anchor's hold. Equal and opposite, at
 * the clamp's face and at the point pulled: a light ship pulled to a heavy one does the moving. Server only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class MagClampPull {
    /** An impulse planned for one ship, at {@code local} in its own plot, in the world's directions. */
    private record Push(Vec3 local, Vec3 impulse) {}

    private static final Map<LevelAccessor, Set<MagClampBlockEntity>> LOADED = new ConcurrentHashMap<>();
    private static final Map<LevelAccessor, Map<UUID, List<Push>>> PLANNED = new ConcurrentHashMap<>();

    private MagClampPull() {}

    /** A clamp came into its level on the server: placed, or its chunk loaded. */
    static void add(MagClampBlockEntity clamp) {
        if (clamp.getLevel() instanceof ServerLevel level) {
            LOADED.computeIfAbsent(level, key -> ConcurrentHashMap.newKeySet()).add(clamp);
        }
    }

    /** The loaded clamps built into the ship {@code ship} in {@code level}. */
    static java.util.List<MagClampBlockEntity> aboard(ServerLevel level, UUID ship) {
        Set<MagClampBlockEntity> clamps = LOADED.get(level);
        if (clamps == null) {
            return java.util.List.of();
        }
        java.util.List<MagClampBlockEntity> found = new java.util.ArrayList<>();
        for (MagClampBlockEntity clamp : clamps) {
            dev.ryanhcode.sable.sublevel.ServerSubLevel on = clamp.isRemoved() ? null : Ships.shipAt(level, clamp.getBlockPos());
            if (on != null && on.getUniqueId().equals(ship)) {
                found.add(clamp);
            }
        }
        found.sort(java.util.Comparator.comparingLong(clamp -> clamp.getBlockPos().asLong()));
        return found;
    }

    /** A clamp left: broken, or its chunk unloaded. */
    static void remove(MagClampBlockEntity clamp) {
        Set<MagClampBlockEntity> clamps = clamp.getLevel() == null ? null : LOADED.get(clamp.getLevel());
        if (clamps != null) {
            clamps.remove(clamp);
        }
    }

    /** Before the layer walks {@code level}'s ships in a physics step of {@code seconds}: each pulling clamp's pair, and their impulses. */
    public static void plan(ServerLevel level, double seconds) {
        Set<MagClampBlockEntity> clamps = LOADED.get(level);
        if (clamps == null || clamps.isEmpty()) {
            PLANNED.remove(level);
            return;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        double most = Config.MAG_CLAMP_CLOSE_SPEED.get();
        double strength = Config.MAG_CLAMP_PULL.get();
        Map<UUID, List<Push>> plan = new HashMap<>();
        // The closing each pair of ships has been given already this step: several clamps between the same two share one allowance.
        Map<String, Double> given = new HashMap<>();
        for (MagClampBlockEntity clamp : clamps) {
            MagClampBlockEntity.Aim aim = clamp.aim();
            if (aim == null || clamp.isRemoved() || clamp.getLevel() != level || container == null) {
                continue;
            }
            ServerSubLevel own = Ships.shipAt(level, clamp.getBlockPos());
            if (own == null || own.isRemoved() || !(container.getSubLevel(aim.ship()) instanceof ServerSubLevel other) || other == own || other.isRemoved()) {
                continue;
            }
            Vec3 faceLocal = clamp.faceLocal();
            Vec3 face = own.logicalPose().transformPosition(faceLocal);
            Vec3 point = other.logicalPose().transformPosition(aim.local());
            Vec3 between = point.subtract(face);
            double distance = between.length();
            if (!(distance > 1.0e-6)) {
                continue;
            }
            Vec3 way = between.scale(1.0 / distance);
            // A station an Anchor holds, or a vessel a Repair Bay holds, takes back whatever a step gives it: it counts as not moving at all, and the other ship comes.
            boolean ownHeld = com.voidreclaimer.station.AnchorHold.holdsNow(level, own) || com.voidreclaimer.station.BayHolds.isHeld(level, own.getUniqueId());
            boolean otherHeld = com.voidreclaimer.station.AnchorHold.holdsNow(level, other) || com.voidreclaimer.station.BayHolds.isHeld(level, other.getUniqueId());
            String pair = pair(own.getUniqueId(), other.getUniqueId());
            double before = given.getOrDefault(pair, 0.0);
            double closing = MagClampPullMath.closing(ShipPush.hullSpeed(own, face), ShipPush.hullSpeed(other, point), way) + before;
            double ownMass = ownHeld ? Double.POSITIVE_INFINITY : mass(own);
            double otherMass = otherHeld ? Double.POSITIVE_INFINITY : mass(other);
            double impulse = MagClampPullMath.impulse(ownMass, otherMass, closing, most, strength, seconds);
            if (impulse > 0.0) {
                given.put(pair, before + impulse / MagClampPullMath.shared(ownMass, otherMass));
                if (!ownHeld) {
                    plan.computeIfAbsent(own.getUniqueId(), id -> new ArrayList<>()).add(new Push(faceLocal, way.scale(impulse)));
                }
                if (!otherHeld) {
                    plan.computeIfAbsent(other.getUniqueId(), id -> new ArrayList<>()).add(new Push(aim.local(), way.scale(-impulse)));
                }
            }
        }
        if (plan.isEmpty()) {
            PLANNED.remove(level);
        } else {
            PLANNED.put(level, plan);
        }
    }

    /** {@code ship}'s part of this step's pulls, in its place in the layer's order. */
    public static void pull(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle) {
        Map<UUID, List<Push>> plan = PLANNED.get(level);
        List<Push> pushes = plan == null ? null : plan.get(ship.getUniqueId());
        if (pushes == null) {
            return;
        }
        Quaterniond toShip = new Quaterniond(Ships.orientation(ship)).conjugate();
        for (Push push : pushes) {
            // Sable takes an impulse and its point in the ship's own coordinates.
            Vector3d impulse = toShip.transform(new Vector3d(push.impulse().x, push.impulse().y, push.impulse().z));
            handle.applyImpulseAtPoint(new Vector3d(push.local().x, push.local().y, push.local().z), impulse);
        }
    }

    /** One key for two ships, whichever way round. */
    private static String pair(UUID one, UUID other) {
        return one.compareTo(other) < 0 ? one + "|" + other : other + "|" + one;
    }

    /**
     * The ways clamps pull {@code ship} now, toward what pulls it, as unit directions in the world: a clamp aboard it pulling another
     * ship, or another ship's clamp pulling it. For its Helm, whose dampener leaves that closing alone ({@link MagClampPullMath#leaveOut}).
     */
    public static List<Vec3> waysOn(ServerLevel level, ServerSubLevel ship) {
        Set<MagClampBlockEntity> clamps = LOADED.get(level);
        if (clamps == null || clamps.isEmpty()) {
            return List.of();
        }
        List<Vec3> ways = new ArrayList<>();
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (MagClampBlockEntity clamp : clamps) {
            MagClampBlockEntity.Aim aim = clamp.aim();
            if (aim == null || clamp.isRemoved() || container == null) {
                continue;
            }
            ServerSubLevel own = Ships.shipAt(level, clamp.getBlockPos());
            boolean aboard = own == ship;
            if (own == null || !(aboard || aim.ship().equals(ship.getUniqueId()))
                    || !(container.getSubLevel(aim.ship()) instanceof ServerSubLevel other) || other.isRemoved()) {
                continue;
            }
            Vec3 between = other.logicalPose().transformPosition(aim.local()).subtract(own.logicalPose().transformPosition(clamp.faceLocal()));
            double distance = between.length();
            if (distance > 1.0e-6) {
                ways.add(between.scale((aboard ? 1.0 : -1.0) / distance));
            }
        }
        return ways;
    }

    /** Whether a clamp aboard {@code own} holds the ship {@code other} already: there is nothing left to pull it in by. */
    static boolean heldAboard(ServerLevel level, ServerSubLevel own, UUID other) {
        Set<MagClampBlockEntity> clamps = LOADED.get(level);
        if (clamps == null) {
            return false;
        }
        for (MagClampBlockEntity clamp : clamps) {
            if (!clamp.isRemoved() && other.equals(clamp.held()) && Ships.shipAt(level, clamp.getBlockPos()) == own) {
                return true;
            }
        }
        return false;
    }

    /** After the layer walked {@code level}'s ships: this step's plan is spent. */
    public static void endStep(ServerLevel level) {
        PLANNED.remove(level);
    }

    private static double mass(ServerSubLevel ship) {
        return ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LOADED.remove(event.getLevel());
        PLANNED.remove(event.getLevel());
    }
}
