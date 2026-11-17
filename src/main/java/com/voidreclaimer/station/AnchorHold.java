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
    }

    /** A station's last stop paid for, and every step's payment in the last second. */
    private static final class Stops {
        long lastTick = Long.MIN_VALUE;
        long lastCost;
        long lastPaid;
        final java.util.ArrayDeque<long[]> recent = new java.util.ArrayDeque<>();

        void note(long tick, long cost, long paid) {
            if (cost > 0) {
                lastTick = tick;
                lastCost = cost;
                lastPaid = paid;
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

    /** The Anchor {@code anchor} takes hold anew: what it said as a block of the same id went no longer counts. */
    static void forgetLetGo(ServerLevel level, UUID anchor) {
        Loaded loaded = LEVELS.get(level);
        if (loaded != null && !loaded.letGo.isEmpty()) {
            loaded.letGo.removeIf(told -> told.anchor().equals(anchor));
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
        Loaded loaded = LEVELS.get(level);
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
            return;
        }
        loaded.stops.computeIfAbsent(ship.getUniqueId(), id -> new Stops()).note(level.getGameTime(), cost, paid);
        double left = AnchorRules.left(cost, paid);
        if (left == 0.0 && exact - cost > 0.0) {
            loaded.owed.put(ship.getUniqueId(), exact - cost);
        } else {
            loaded.owed.remove(ship.getUniqueId());
        }
        handle.addLinearAndAngularVelocity(speed.mul(left - 1.0), turning.mul(left - 1.0));
        if (left == 0.0) {
            // Stopped on purpose: the keeper would otherwise give a slow, steady station its speeds back.
            ShipKeeper.letRest(ship, true, true);
        }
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

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
