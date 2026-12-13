package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipCrossedBlackHoleEvent;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.SeatsAway;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.mixin.EntitySectionManagerAccessor;
import com.voidreclaimer.mixin.ServerLevelEntitiesAccessor;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipEvents;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.AABB;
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
 * Backup Cores leave their owners' lists first, as Sable's removal breaks no block, and its Uplink Seats, and the bodies left aboard
 * through their own Uplinks, are lost to whoever is linked from them, so a wake goes clear of the reach ({@code Links.mayWakeAtStart}), or,
 * for one away, at their next login ({@link SeatsAway}). Its crew, seated, standing or held aboard, go with it: each
 * is taken as a body that crossed, which an addon can still spare (it is then left where it was, with no ship). So does everything else
 * aboard, a mob, an item, a helper drone, held, standing or seated, each taken as a loose thing that crossed ({@link BlackHoleLoose}).
 * Aboard, a thing's own crossing does not count ({@link #aboard}):
 * the vessel's decides, so one an addon keeps keeps its crew and all aboard. Ahead of the link's own tick, so a shell flown aboard is gone
 * and its mind home in the same tick.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleShips {
    /** Where each vessel's middle was at the last server tick, by Sable's id for it. Server thread only. */
    private static final Map<UUID, Vec3> LAST = new HashMap<>();

    private BlackHoleShips() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.BLACK_HOLE_SHIPS, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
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

    /**
     * Takes {@code ship} into {@code hole} now, as a live crossing of its edge does, for one that crossed it while it was away (black holes
     * Phase 5, the orbit catch-up): an addon is asked first ({@link ShipCrossedBlackHoleEvent}), and one it spares is left as it is; a
     * listener that throws counts as no answer, so one bad addon cannot stop the catch-up for every vessel after it. Server thread, outside
     * any physics step ({@code ship/motion/CLAUDE.md}). Returns whether the vessel was taken.
     */
    public static boolean takeNow(ServerSubLevel ship, BlackHoles.Hole hole) {
        if (ship.isRemoved() || !(ship.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return false;
        }
        ShipCrossedBlackHoleEvent asked = ShipEvents.ask(new ShipCrossedBlackHoleEvent(level, ship.getUniqueId(), ship.getName(), hole.kindId(),
                hole.centre(), hole.edge()), "the vessel is taken as if no addon had answered");
        if (asked != null && asked.isCanceled()) {
            return false;
        }
        take(level, container, ship, hole);
        LAST.remove(ship.getUniqueId());
        return ship.isRemoved();
    }

    /**
     * {@code ship} was moved on purpose to {@code to} (its middle), by a catch-up or a jump: the edge's next look draws its path from there,
     * not from where it was, so a move across a chord of the edge is not a crossing. Called in the tick of the move, after it shows in the
     * vessel's {@code logicalPose} (a teleport does at once), and before the edge looks at {@code ServerTickEvent.Post} at HIGH: so during
     * the level's tick or at HIGHEST. Called a tick early, the edge's look writes over it. Server thread.
     */
    public static void moved(UUID ship, Vec3 to) {
        LAST.put(ship, to);
    }

    /**
     * How far past a vessel's box, in blocks, an entity standing on it, riding on it or seated at it is looked for when the edge takes it:
     * Sable tracks one that has stepped or jumped off for a while, and a body held in the frame is looked for apart from this.
     */
    static final double NEAR = 32.0;

    /** Removes {@code ship} for good, with its Backup Cores off their owners' lists and its crew, and all else aboard, taken with it. */
    private static void take(ServerLevel level, ServerSubLevelContainer container, ServerSubLevel ship, BlackHoles.Hole hole) {
        if (ship.isRemoved()) {
            return;
        }
        VoidReclaimer.LOGGER.info("A black hole's edge took the vessel {} ({}) by the {} at {}", ship.getName(), ship.getUniqueId(), hole.kindId(), hole.centre());
        boolean seatsLost = false;
        List<UUID> seats = new ArrayList<>();
        for (BlockPos pos : Ships.blocksOf(level, ship)) {
            if (level.getBlockEntity(pos) instanceof BackupCoreBlockEntity core) {
                BackupCores.onCoreRemoved(level, pos.immutable(), core.owner());
            } else if (level.getBlockEntity(pos) instanceof UplinkSeatBlockEntity seat) {
                // Nor does Sable tell a seat aboard it is gone: whoever is linked from it has lost it, so their wake goes clear of the reach.
                seatsLost |= seat.lost();
                seats.add(seat.id());
            }
        }
        seatsLost |= BodyUplink.vesselGone(level, ship.getUniqueId());
        // Whoever is away linked from a seat aboard, or with a body left aboard, is told at their next login (SeatsAway).
        SeatsAway.vesselTaken(level.getServer(), seats, ship.getUniqueId());
        if (seatsLost) {
            // Sable writes the removal on its own schedule: a crash that kept it and lost the mark would leave the start a seat that
            // stands, which nothing could mark lost again once the vessel is gone. The player files go to disk now (rare: one vessel).
            Links.saveNow(level.getServer());
        }
        List<ServerPlayer> crew = crewOf(level, ship);
        // Those back from a logout aboard it and not aboard again yet (a body waiting for it to load, a pilot whose seat went with the
        // unload) go with it as if aboard (CrewAway).
        for (ServerPlayer armed : CrewAway.armedFor(level, ship.getUniqueId())) {
            if (!crew.contains(armed)) {
                crew.add(armed);
            }
        }
        // Those near the vessel, those in its plot (a Create seat's entity stands there, and what rides it with it) and those held in its
        // frame wherever they are (a field aboard holds out past its hull), not the whole level.
        Set<Entity> near = new LinkedHashSet<>(level.getEntities((Entity) null, box(ship.boundingBox()).inflate(NEAR), entity -> true));
        // A plot's entity sections are not counted as accessible, so no box search reaches them: they are read chunk by chunk, as Sable
        // reads them when it removes a vessel.
        EntitySectionStorage<?> sections = ((EntitySectionManagerAccessor) ((ServerLevelEntitiesAccessor) level).void_reclaimer$entityManager())
                .void_reclaimer$sectionStorage();
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            sections.getExistingSectionsInChunk(holder.getPos().toLong())
                    .forEach(section -> section.getEntities().forEach(entity -> near.add((Entity) entity)));
        }
        near.addAll(Holds.held(level));
        // What rides one of them goes with it, wherever it stands: a cow on a Create seat is not in the seat's plot section.
        for (Entity entity : List.copyOf(near)) {
            entity.getIndirectPassengers().forEach(near::add);
        }
        List<Entity> others = new ArrayList<>();
        for (Entity entity : near) {
            if (!(entity instanceof Player) && !entity.isRemoved() && aboard(level, entity, ship)) {
                others.add(entity);
            }
        }
        List<Entity> leaving = new ArrayList<>(crew);
        leaving.addAll(others);
        for (Entity entity : leaving) {
            if (entity.getVehicle() != null) {
                entity.stopRiding();
            }
            if (Holds.isHeld(entity)) {
                Holds.shipGone(entity);
            }
        }
        // Those who logged out aboard it are taken at their next login; marked before the removal, which ends every line not marked.
        CrewAway.lost(level, ship.getUniqueId(), hole, crew);
        container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        for (ServerPlayer player : crew) {
            BlackHoleEdge.take(player, hole);
        }
        for (Entity entity : others) {
            BlackHoleLoose.takeAboard(entity, hole);
        }
    }

    /**
     * Whether {@code entity} is aboard a vessel here: seated at it, standing on it, riding something that is, held in its frame, or held
     * to the world's blocks standing on its deck ({@link Holds#vesselOf}), as {@link #crewOf} counts a crew. The vessel's own crossing decides for all aboard, not their own ({@link BlackHoleEdge},
     * {@link BlackHoleLoose}), so an addon that spares the vessel spares them.
     */
    static boolean aboard(Entity entity) {
        return vesselOf(entity) != null;
    }

    /**
     * The vessel {@code entity} is aboard, as {@link #aboard} counts it: the one whose Helm it sits at, the one it stands on or rides
     * something on, the one whose frame holds it, or the one whose deck it stands on held to the world's blocks; null when it is aboard
     * none. A Helm's computer hears a black hole its vessel's crew
     * found ({@code compat/cc/CCEventBridge}).
     */
    @Nullable
    public static SubLevel vesselOf(Entity entity) {
        Level level = entity.level();
        if (entity.getVehicle() instanceof HelmSeat seat) {
            SubLevel seated = Ships.shipAt(level, seat.helmPos());
            if (seated != null) {
                return seated;
            }
        }
        SubLevel standing = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
        if (standing != null && !standing.isRemoved()) {
            return standing;
        }
        return Holds.vesselOf(entity);
    }

    private static AABB box(BoundingBox3dc box) {
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    /** Whether {@code entity} is aboard {@code ship}, as {@link #aboard} counts it. */
    private static boolean aboard(ServerLevel level, Entity entity, ServerSubLevel ship) {
        if (entity.getVehicle() instanceof HelmSeat seat && Ships.shipAt(level, seat.helmPos()) == ship) {
            return true;
        }
        if (Sable.HELPER.getTrackingOrVehicleSubLevel(entity) == ship) {
            return true;
        }
        return Holds.vesselOf(entity) == ship;
    }

    /**
     * Who goes with {@code ship}: the players seated at it or standing on it, as a portal crossing counts them, and those held in its frame
     * or held to the world's blocks on its deck ({@link Holds#vesselOf}), whom Sable does not track.
     */
    static List<ServerPlayer> crewOf(ServerLevel level, ServerSubLevel ship) {
        List<ServerPlayer> crew = ShipPortalTravel.crewOf(level, ship);
        for (ServerPlayer player : level.players()) {
            if (Holds.vesselOf(player) == ship && !crew.contains(player)) {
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
