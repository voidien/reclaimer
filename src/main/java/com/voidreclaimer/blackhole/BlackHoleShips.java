package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipCrossedBlackHoleEvent;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3dc;

/**
 * A black hole's edge takes a vessel that crosses it, blocks and all (black holes Phase 2, `docs/design/plans.md`, "Danger"): a ship, a
 * station or a rock Sable moves. Once a server tick, after every level has ticked and so outside any physics step (a ship is never removed
 * mid-step, {@code ship/motion/CLAUDE.md}), the path each vessel's middle took since the last tick is checked against the edge of the
 * black hole nearest it, as a body's is ({@link BlackHoleEdge}, whose jump rule it shares). A vessel inside, or one whose path passed
 * inside, is removed for good after an addon has had its say ({@link ShipCrossedBlackHoleEvent}), with every block and all they hold. Its
 * Backup Cores leave their owners' lists first, as Sable's removal breaks no block. Its crew, seated, standing or held aboard, go with it: each
 * is taken as a body that crossed, which an addon can still spare (it is then left where it was, with no ship). Aboard, a body's own
 * crossing does not count ({@link #aboard}): the vessel's decides, so one an addon keeps keeps its crew. Ahead of the link's own
 * tick, so a shell flown aboard is gone and its mind home in the same tick.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleShips {
    /** Where each vessel's middle was at the last server tick, by Sable's id for it. Server thread only. */
    private static final Map<UUID, Vec3> LAST = new HashMap<>();

    private BlackHoleShips() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onServerTick(ServerTickEvent.Post event) {
        Map<UUID, Vec3> seen = new HashMap<>();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            ServerSubLevelContainer container = ModDimensions.isDeepSpace(level) ? SubLevelContainer.getContainer(level) : null;
            if (container == null || container.getAllSubLevels().isEmpty()) {
                continue;
            }
            List<ServerSubLevel> taken = new ArrayList<>();
            List<BlackHoles.Hole> holes = new ArrayList<>();
            for (ServerSubLevel ship : container.getAllSubLevels()) {
                if (ship.isRemoved()) {
                    continue;
                }
                Vector3dc at = ship.logicalPose().position();
                Vec3 now = new Vec3(at.x(), at.y(), at.z());
                Vec3 last = LAST.get(ship.getUniqueId());
                Vec3 from = last != null && last.distanceToSqr(now) <= BlackHoleEdge.JUMP * BlackHoleEdge.JUMP ? last : now;
                seen.put(ship.getUniqueId(), now);
                BlackHoles.Hole hole = BlackHolePull.nearest(level, now.x, now.z);
                if (hole != null && BlackHoleEdge.crosses(from, now, hole.centre(), hole.edge())) {
                    taken.add(ship);
                    holes.add(hole);
                }
            }
            for (int i = 0; i < taken.size(); i++) {
                ServerSubLevel ship = taken.get(i);
                BlackHoles.Hole hole = holes.get(i);
                // A listener told of one taken earlier this tick may have removed this one.
                if (!ship.isRemoved() && !NeoForge.EVENT_BUS.post(new ShipCrossedBlackHoleEvent(level, ship.getUniqueId(), ship.getName(), hole.kindId(), hole.centre(), hole.edge())).isCanceled()) {
                    take(level, container, ship, hole);
                    seen.remove(ship.getUniqueId());
                }
            }
        }
        LAST.clear();
        LAST.putAll(seen);
    }

    /** Removes {@code ship} for good, with its Backup Cores off their owners' lists and its crew taken with it. */
    private static void take(ServerLevel level, ServerSubLevelContainer container, ServerSubLevel ship, BlackHoles.Hole hole) {
        if (ship.isRemoved()) {
            return;
        }
        VoidReclaimer.LOGGER.info("A black hole's edge took the vessel {} ({}) by the {} at {}", ship.getName(), ship.getUniqueId(), hole.kindId(), hole.centre());
        for (BlockPos pos : Ships.blocksOf(level, ship)) {
            if (level.getBlockEntity(pos) instanceof BackupCoreBlockEntity core) {
                BackupCores.onCoreRemoved(level, pos.immutable(), core.owner());
            }
        }
        List<ServerPlayer> crew = crewOf(level, ship);
        for (ServerPlayer player : crew) {
            if (player.getVehicle() != null) {
                player.stopRiding();
            }
            if (Holds.isHeld(player)) {
                Holds.shipGone(player);
            }
        }
        container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        for (ServerPlayer player : crew) {
            BlackHoleEdge.take(player, hole);
        }
    }

    /**
     * Whether {@code player} is aboard a vessel here: seated at it, standing on it or held in its frame, as {@link #crewOf} counts them.
     * The vessel's own crossing decides for its crew, not their own ({@link BlackHoleEdge}), so an addon that spares the vessel spares them.
     */
    static boolean aboard(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (player.getVehicle() instanceof HelmSeat seat && Ships.shipAt(level, seat.helmPos()) != null) {
            return true;
        }
        SubLevel standing = Sable.HELPER.getTrackingOrVehicleSubLevel(player);
        if (standing != null && !standing.isRemoved()) {
            return true;
        }
        Hold hold = Holds.of(player);
        return hold != null && Holds.ship(level, hold.ship) != null;
    }

    /**
     * Who goes with {@code ship}: the players seated at it or standing on it, as a portal crossing counts them, and those held in its frame,
     * whom Sable does not track.
     */
    static List<ServerPlayer> crewOf(ServerLevel level, ServerSubLevel ship) {
        List<ServerPlayer> crew = ShipPortalTravel.crewOf(level, ship);
        for (ServerPlayer player : level.players()) {
            Hold hold = Holds.of(player);
            if (hold != null && ship.getUniqueId().equals(hold.ship) && !crew.contains(player)) {
                crew.add(player);
            }
        }
        return crew;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LAST.clear();
    }
}
