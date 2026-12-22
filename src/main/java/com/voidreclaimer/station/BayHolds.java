package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipKeeper;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The vessels Repair Bays hold still (crash plan PR 7, bay-hold), per level, and the hold itself: a step of the ship layer
 * ({@code ship/motion/ShipLayer}, after the Station Anchor's hold, before the speed limit). Each physics step a held vessel's speeds are
 * taken away and the keeper is told it was stopped on purpose, as {@link AnchorHold} does, at no cost. Its flyer lets it go: a pilot
 * at any of its Helms holding a key, or with nobody seated a script's axes, for {@code repairBay.letGoTicks} ticks in a row, and the step
 * that sees the last of them does not stop it, so that push is its own. A vessel removed or unloaded is dropped at once (a Sable observer,
 * as {@code ship/MagClamps}); the bay itself decides each tick which vessel it holds ({@link RepairBayBlockEntity}). Kept while the level
 * is loaded, never saved: a bay that loads holds again what is inside it.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BayHolds {
    /** Ticks between looks for the held vessel's Helms: a Helm built aboard while it is held counts within a second. */
    public static final int HELM_LOOK = 20;

    /**
     * One held vessel: the bay that holds it, its Helms as last found, the ticks in a row its flyer has asked to move, and for a bay aboard
     * a ship the joint that keeps it still against that carrier.
     */
    private static final class Holding {
        final RepairBayBlockEntity bay;
        /** The joint to the carrier for a bay aboard a ship (bay-on-ship-hold); null on a bay in the world, or while Sable made none. */
        @Nullable
        PhysicsConstraintHandle joint;
        List<BlockPos> helms = List.of();
        /** Half the least long: a whole one would overflow the first look's {@code now - helmsFound}, and never look. */
        long helmsFound = Long.MIN_VALUE / 2;
        int pushTicks;
        long counted = Long.MIN_VALUE;

        Holding(RepairBayBlockEntity bay) {
            this.bay = bay;
        }
    }

    private static final Map<LevelAccessor, Map<UUID, Holding>> LEVELS = new ConcurrentHashMap<>();

    private BayHolds() {}

    /**
     * {@code bay} holds {@code ship} from the next physics step; a vessel it holds already keeps its count. A bay aboard a ship
     * ({@code carrier} not null) holds it by a Sable fixed joint as the two lie now, with contacts between them off, so it rides along as
     * the carrier flies and turns; the joint is never saved, and is made again on the first take after a load or after Sable dropped it.
     */
    static void take(ServerLevel level, ServerSubLevel ship, RepairBayBlockEntity bay, @Nullable ServerSubLevel carrier) {
        Map<UUID, Holding> held = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        Holding was = held.get(ship.getUniqueId());
        if (was == null || was.bay != bay) {
            if (was != null) {
                RockJoints.drop(was.joint);
            }
            was = new Holding(bay);
            held.put(ship.getUniqueId(), was);
        }
        if (carrier != null && !carrier.isRemoved() && !RockJoints.holds(was.joint)) {
            was.joint = join(level, carrier, ship);
        }
    }

    /** A fixed joint between {@code carrier} and {@code ship} as they lie now, at the vessel's centre, contacts off; null if Sable made none. */
    @Nullable
    private static PhysicsConstraintHandle join(ServerLevel level, ServerSubLevel carrier, ServerSubLevel ship) {
        Vector3d middle = new Vector3d(ship.logicalPose().position());
        Vector3d onCarrier = carrier.logicalPose().transformPositionInverse(new Vector3d(middle));
        Vector3d onShip = ship.logicalPose().transformPositionInverse(new Vector3d(middle));
        Quaterniond turn = new Quaterniond(carrier.logicalPose().orientation()).conjugate().mul(new Quaterniond(ship.logicalPose().orientation()));
        PhysicsConstraintHandle joint = SubLevelPhysicsSystem.require(level).getPipeline().addConstraint(carrier, ship,
                new FixedConstraintConfiguration(onCarrier, onShip, turn));
        if (joint != null) {
            joint.setContactsEnabled(false);
        }
        return joint;
    }

    /** Whether {@code ship} is held to a carrier by a joint now (bay-on-ship-hold). */
    public static boolean joined(Level level, UUID ship) {
        Map<UUID, Holding> held = LEVELS.get(level);
        Holding holding = held == null ? null : held.get(ship);
        return holding != null && RockJoints.holds(holding.joint);
    }

    /** {@code bay} holds {@code ship} no more; a hold of another bay's is left alone. */
    static void letGo(Level level, UUID ship, RepairBayBlockEntity bay) {
        Map<UUID, Holding> held = LEVELS.get(level);
        if (held != null) {
            held.computeIfPresent(ship, (id, holding) -> {
                if (holding.bay != bay) {
                    return holding;
                }
                RockJoints.drop(holding.joint);
                return null;
            });
        }
    }

    /** Whether a loaded Repair Bay holds {@code ship} now. */
    public static boolean isHeld(Level level, UUID ship) {
        Map<UUID, Holding> held = LEVELS.get(level);
        return held != null && held.containsKey(ship);
    }

    /**
     * Whether a loaded Repair Bay holds {@code ship} now, or would at its next judgement: formed as saved, with the vessel wholly inside its
     * box and not let go, whatever its status (one whose frame is partly unloaded judges nothing until it sees the whole frame). The orbit
     * catch-up asks this, so a vessel a bay keeps is not flown on before the bay has judged it after a reload (bay-hold-joined-after-reload).
     */
    public static boolean heldOrKept(ServerLevel level, ServerSubLevel ship) {
        if (isHeld(level, ship.getUniqueId())) {
            return true;
        }
        for (RepairBayBlockEntity bay : RepairBays.view(level)) {
            if (bay.wouldHold(level, ship)) {
                return true;
            }
        }
        return false;
    }

    /** The bay that holds {@code ship}, or null. */
    @Nullable
    public static RepairBayBlockEntity holder(Level level, UUID ship) {
        Map<UUID, Holding> held = LEVELS.get(level);
        Holding holding = held == null ? null : held.get(ship);
        return holding == null ? null : holding.bay;
    }

    /** Whether the vessel {@code ship} is held and has none of our Helms, so no thrust lets it go; as found at the last look, false before it. */
    public static boolean helmless(Level level, UUID ship) {
        Map<UUID, Holding> held = LEVELS.get(level);
        Holding holding = held == null ? null : held.get(ship);
        return holding != null && holding.helmsFound >= 0 && holding.helms.isEmpty();
    }

    /** One physics step for {@code ship} (from {@code ShipLayer}, after the Station Anchor's hold and before the speed limit). */
    public static void hold(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle) {
        Map<UUID, Holding> held = LEVELS.get(level);
        if (held == null || held.isEmpty()) {
            return;
        }
        UUID id = ship.getUniqueId();
        Holding holding = held.get(id);
        if (holding == null) {
            return;
        }
        if (holding.bay.isRemoved()) {
            held.remove(id);
            RockJoints.drop(holding.joint);
            return;
        }
        long now = level.getGameTime();
        if (holding.counted != now) {
            // Counted once a tick, at its first step: the flyer's keys change only between ticks.
            holding.counted = now;
            holding.pushTicks = BayHoldRules.pushTicks(holding.pushTicks, flyerAsks(level, ship, holding, now));
            if (BayHoldRules.letsGo(holding.pushTicks, Config.REPAIR_BAY_LET_GO_TICKS.get())) {
                held.remove(id);
                RockJoints.drop(holding.joint);
                // Every other bay it is wholly inside lets it go too, or one round the holder would take it the next tick; the holder
                // last, so its LetGo is told with every bay's state changed.
                for (RepairBayBlockEntity other : RepairBays.loaded(level)) {
                    if (other != holding.bay) {
                        other.letGoIfInside(ship, com.voidreclaimer.api.event.RepairBayEvent.LetGo.Reason.THRUST);
                    }
                }
                holding.bay.letGo(id, com.voidreclaimer.api.event.RepairBayEvent.LetGo.Reason.THRUST);
                // Not stopped this step: the push the flyer just gave is its own, or the hold would eat it.
                return;
            }
        }
        if (RockJoints.holds(holding.joint)) {
            // Aboard a ship the joint keeps it still against the carrier: taking its speeds away would stop it against the world.
            return;
        }
        Vector3d speed = handle.getLinearVelocity(new Vector3d());
        Vector3d turning = handle.getAngularVelocity(new Vector3d());
        if (speed.lengthSquared() > 0.0 || turning.lengthSquared() > 0.0) {
            handle.addLinearAndAngularVelocity(speed.negate(), turning.negate());
        }
        // Stopped on purpose: the keeper would otherwise give a slow vessel its speeds back.
        ShipKeeper.letRest(ship, true, true);
    }

    /** Whether whoever flies one of {@code ship}'s Helms asks it to move or turn now ({@link HelmBlockEntity#flyingAsked}). */
    private static boolean flyerAsks(ServerLevel level, ServerSubLevel ship, Holding holding, long now) {
        if (now - holding.helmsFound >= HELM_LOOK) {
            holding.helms = helmsOf(level, ship);
            holding.helmsFound = now;
        }
        for (BlockPos pos : holding.helms) {
            if (level.getBlockEntity(pos) instanceof HelmBlockEntity helm && helm.flyingAsked()) {
                return true;
            }
        }
        return false;
    }

    /** Whether whoever flies one of {@code ship}'s Helms asks it to move or turn now, its Helms looked for afresh (a computer's {@code start()}). */
    static boolean flyerAsks(ServerLevel level, ServerSubLevel ship) {
        for (BlockPos pos : helmsOf(level, ship)) {
            if (level.getBlockEntity(pos) instanceof HelmBlockEntity helm && helm.flyingAsked()) {
                return true;
            }
        }
        return false;
    }

    private static List<BlockPos> helmsOf(ServerLevel level, ServerSubLevel ship) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockEntity entity : Ships.entitiesOf(level, ship)) {
            if (entity instanceof HelmBlockEntity) {
                out.add(entity.getBlockPos());
            }
        }
        return out;
    }

    /** Called when the mod is constructed: a vessel removed or unloaded is held no more (its bay forgets it on its next tick). */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        Map<UUID, Holding> held = LEVELS.get(server);
                        if (held != null) {
                            Holding gone = held.remove(ship.getUniqueId());
                            if (gone != null) {
                                RockJoints.drop(gone.joint);
                            }
                        }
                    }
                });
            }
        });
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
