package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipKeeper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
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
    private static final class Loaded {
        final Set<StationAnchorBlockEntity> anchors = ConcurrentHashMap.newKeySet();
        long tick = Long.MIN_VALUE;
        Map<UUID, List<StationAnchorBlockEntity>> byShip = Map.of();
        /** Stations whose Anchor said it let go as its block went, so a copy of that Anchor set down in the world doesn't say it again. */
        final Set<UUID> letGo = ConcurrentHashMap.newKeySet();
    }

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

    /** An Anchor's block went while it held {@code ship}, and it has said so. */
    static void letGoTold(ServerLevel level, UUID ship) {
        LEVELS.computeIfAbsent(level, key -> new Loaded()).letGo.add(ship);
    }

    /** Whether an Anchor already said it let {@code ship} go as its block went; asked once, by the Anchor that would say it again. */
    static boolean toldLetGo(ServerLevel level, UUID ship) {
        Loaded loaded = LEVELS.get(level);
        return loaded != null && loaded.letGo.remove(ship);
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

    /** One physics step for {@code ship} (from {@code ShipLayer}, after every push and before the speed limit). */
    public static void hold(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle) {
        List<StationAnchorBlockEntity> anchors = aboard(level, ship);
        if (anchors.isEmpty() || ship.getMassTracker() == null) {
            return;
        }
        Vector3d speed = handle.getLinearVelocity(new Vector3d());
        Vector3d turning = handle.getAngularVelocity(new Vector3d());
        if (speed.lengthSquared() == 0.0 && turning.lengthSquared() == 0.0) {
            return;
        }
        // Sable reports turning about the world's axes; the mass tracker's inertia is in the ship's own frame.
        Vector3d own = new Quaterniond(Ships.orientation(ship)).conjugate().transform(new Vector3d(turning));
        Matrix3d inertia = new Matrix3d(ship.getMassTracker().getInverseInertiaTensor()).invert();
        double energy = AnchorRules.energy(ship.getMassTracker().getMass(), speed, own, inertia);
        long cost = Double.isFinite(energy) ? AnchorRules.cost(energy, Config.ANCHOR_FE_PER_ENERGY.get()) : 0L;
        boolean held = false;
        long paid = 0;
        for (StationAnchorBlockEntity anchor : anchors) {
            if (anchor.holds()) {
                anchor.tell(level);
                held = true;
                paid += anchor.pay(cost - paid);
            }
        }
        if (!held) {
            return;
        }
        double left = AnchorRules.left(cost, paid);
        handle.addLinearAndAngularVelocity(speed.mul(left - 1.0), turning.mul(left - 1.0));
        if (left == 0.0) {
            // Stopped on purpose: the keeper would otherwise give a slow, steady station its speeds back.
            ShipKeeper.letRest(ship, true, true);
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
