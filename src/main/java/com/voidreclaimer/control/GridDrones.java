package com.voidreclaimer.control;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.helper.DroneIndex;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.RelayGraph;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.network.GridDronesPayload;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Grid part 3: the helper drones linked to a grid ({@link Grids}), as {@link GridDronesPayload} sends them. Every drone the world's index
 * holds ({@link DroneIndex}), whoever owns it, a LAN guest's included, is listed when one of its links points into the grid: at a block
 * the grid's look lists ({@link GridCensus#of(Grids.GridRef)}, every block entity of it, uncut, the hidden ones aside), or, on a ship's
 * grid, at any block of the ship's own plot (a mine or collect point on its hull). A drone loaded now ({@code ServerLevel.getEntity}, which
 * loads nothing) is read live: its place, links, mark and next stop; one not loaded is listed as not loaded at the index's last place, with
 * the index's links (the owner's answer {@code cp-drones}). A loaded drone's link into a ship's plot counts only while the ship there is the
 * one the link was made on ({@code HelperDrone.linkShip}, {@code Ships.sameShipAt}): a removed ship's plot goes to the next ship made. A
 * drone not loaded has no such ids in the index, so it goes by the plot alone. Only the drone index is read, never the link list's shell rows, so a shell is
 * never a drone here (link/CLAUDE.md). Loads nothing: a link's ship is found by its plot ({@code Ships.shipAt}), never by its block. Server
 * thread only.
 */
public final class GridDrones {
    /** The link kinds, in the order a drone's links are listed. */
    public static final List<String> KINDS = List.of("source", "destination", "mine", "collect", "repair", "watch");

    private GridDrones() {}

    /**
     * A drone the index holds, as read against one grid: its row, the drone itself when it is loaded now (null otherwise), and its links,
     * those into the grid marked.
     */
    public record Found(DroneIndex.Row row, @Nullable HelperDrone drone, List<GridDronesPayload.Link> links) {
        public Found {
            links = List.copyOf(links);
        }

        /** Whether it is loaded now. */
        public boolean loaded() {
            return drone != null;
        }

        /** Whether a link of it points into the grid. */
        public boolean linked() {
            return GridDrones.linked(links);
        }

        /** Where it is: now when loaded, else its last place. */
        public GlobalPos place() {
            Vec3 at = drone != null ? drone.position() : row.place();
            return GlobalPos.of(drone != null ? drone.level().dimension() : row.dimension(), BlockPos.containing(at));
        }
    }

    /** The drones linked to a grid, in the order sent, at most {@link GridDronesPayload#MOST}, and how many the cap left out. */
    public record Listed(List<Found> drones, int cut) {
        public Listed {
            drones = List.copyOf(drones);
        }
    }

    /** {@code links}' links in {@link #KINDS} order, each marked by whether {@code here} takes its block. Pure. */
    public static List<GridDronesPayload.Link> links(HelperLinks links, Predicate<BlockPos> here) {
        List<Optional<BlockPos>> places = List.of(links.source(), links.destination(), links.mine(), links.collect(), links.repair(), links.watch());
        List<GridDronesPayload.Link> out = new ArrayList<>();
        for (int i = 0; i < KINDS.size(); i++) {
            Optional<BlockPos> pos = places.get(i);
            if (pos.isPresent()) {
                out.add(new GridDronesPayload.Link(KINDS.get(i), pos.get(), here.test(pos.get())));
            }
        }
        return out;
    }

    /** Whether any of {@code links} points into the grid. Pure. */
    public static boolean linked(List<GridDronesPayload.Link> links) {
        return links.stream().anyMatch(GridDronesPayload.Link::here);
    }

    /**
     * {@code all} with the loaded ones first, each group in its own order, cut at {@code most}; the second value is how many the cut left
     * out. Pure.
     */
    public static <T> Cut<T> order(List<T> all, Predicate<T> loaded, int most) {
        List<T> ordered = new ArrayList<>(all.size());
        all.stream().filter(loaded).forEach(ordered::add);
        all.stream().filter(loaded.negate()).forEach(ordered::add);
        int kept = Math.min(most, ordered.size());
        return new Cut<>(List.copyOf(ordered.subList(0, kept)), ordered.size() - kept);
    }

    /** A list cut at a cap, and how many the cap left out. */
    public record Cut<T>(List<T> kept, int cut) {}

    /**
     * Whether a link to {@code pos} in {@code dimension} points into {@code grid}: at a place {@code listed} holds (the look's block
     * entities), or, on a ship's grid, in the ship's plot. Loads nothing.
     */
    static boolean into(Grids.GridRef grid, Set<BlockPos> listed, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, BlockPos pos) {
        if (!dimension.equals(grid.level().dimension())) {
            return false;
        }
        if (listed.contains(pos)) {
            return true;
        }
        return grid.ship() != null && Ships.shipAt(grid.level(), pos) == grid.ship();
    }

    /** Every drone the index holds, read against {@code grid}, in the index's order: those linked to it and those not. */
    public static List<Found> walk(Grids.GridRef grid) {
        MinecraftServer server = grid.level().getServer();
        Set<BlockPos> listed = new HashSet<>();
        for (GridRow row : GridCensus.of(grid).listed()) {
            if (row.place().dimension().equals(grid.level().dimension())) {
                listed.add(row.place().pos());
            }
        }
        List<Found> found = new ArrayList<>();
        for (DroneIndex.Row row : DroneIndex.of(server).rows()) {
            HelperDrone drone = loaded(server, row);
            HelperLinks links = drone != null ? drone.links() : row.links();
            var dimension = links.dimension().orElse(drone != null ? drone.level().dimension() : row.dimension());
            // A loaded drone keeps the ship each link in a plot was made on: a plot reused by a new ship is not that link's ship
            // (Ships.sameShipAt). The index keeps no ship ids, so a drone not loaded goes by the plot alone.
            found.add(new Found(row, drone, links(links, pos -> into(grid, listed, dimension, pos)
                    && (drone == null || drone.linkShip(pos).map(kept -> Ships.sameShipAt(grid.level(), pos, kept)).orElse(true)))));
        }
        return found;
    }

    /** The drones linked to {@code grid}, loaded ones first, cut at {@link GridDronesPayload#MOST}. */
    public static Listed of(Grids.GridRef grid) {
        Cut<Found> cut = order(walk(grid).stream().filter(Found::linked).toList(), Found::loaded, GridDronesPayload.MOST);
        return new Listed(cut.kept(), cut.cut());
    }

    /** {@code player}'s drones answer: the drones linked to its grid, or {@link GridDronesPayload#NONE} off any grid or spectating. */
    public static GridDronesPayload payload(ServerPlayer player) {
        return player.isSpectator() ? GridDronesPayload.NONE : payload(player, Signal.fromBody(player));
    }

    /** As {@link #payload(ServerPlayer)}, read with {@code signal}, the body's signal the whole ask shares. */
    public static GridDronesPayload payload(ServerPlayer player, Signal.FromBody signal) {
        if (player.isSpectator()) {
            return GridDronesPayload.NONE;
        }
        Grids.GridRef grid = Grids.of(player);
        if (grid == null) {
            return GridDronesPayload.NONE;
        }
        Listed listed = of(grid);
        List<GridDronesPayload.Drone> drones = new ArrayList<>();
        for (Found found : listed.drones()) {
            drones.add(drone(player, signal, found));
        }
        return new GridDronesPayload(drones, listed.cut());
    }

    private static GridDronesPayload.Drone drone(ServerPlayer player, Signal.FromBody signal, Found found) {
        Optional<String> owner = found.row().owner().map(id -> com.voidreclaimer.network.ControlRowsPayload.cap(ownerName(player.server, id), GridDronesPayload.OWNER_CHARS));
        HelperDrone drone = found.drone();
        if (drone == null) {
            return new GridDronesPayload.Drone(found.row().drone(), owner, found.place(), -1.0, GridDronesPayload.NOT_LOADED, "", -1f, found.links());
        }
        RelayGraph.Reading reading = signal.at(drone.level().dimension(), drone.position());
        double distance = drone.level().dimension() == player.level().dimension() ? drone.position().distanceTo(player.position()) : -1.0;
        return new GridDronesPayload.Drone(found.row().drone(), owner, found.place(), distance, drone.mark().name().toLowerCase(Locale.ROOT),
                drone.nextStopReach().name().toLowerCase(Locale.ROOT), reading.reachable() ? (float) reading.strength() : -1f, found.links());
    }

    /** The drone {@code row} names, when it is loaded now in its level: looked up by id, which loads nothing. */
    @Nullable
    static HelperDrone loaded(MinecraftServer server, DroneIndex.Row row) {
        ServerLevel level = server.getLevel(row.dimension());
        Entity entity = level == null ? null : level.getEntity(row.drone());
        return entity instanceof HelperDrone drone && !drone.isRemoved() ? drone : null;
    }

    /** An owner's name: online, or as the server's profile cache has it, else the first 8 characters of the id. */
    public static String ownerName(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        var cache = server.getProfileCache();
        return (cache == null ? Optional.<GameProfile>empty() : cache.get(id)).map(GameProfile::getName).orElse(id.toString().substring(0, 8));
    }
}
