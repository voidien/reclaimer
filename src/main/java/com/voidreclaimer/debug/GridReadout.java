package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.control.CarrierWalk;
import com.voidreclaimer.control.ControlRows;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.control.GridDrones;
import com.voidreclaimer.control.GridRows;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.control.RelayGrids;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.network.GridDronesPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.StationHeart;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug grid [player]}: what the Control Panel's grid walk finds for a player ({@code control/Grids}, {@code control/GridCensus}).
 * Which grid it has and by which of {@link Aboard#shipOf}'s ways (held in the ship's frame, seated at its Helm, or counted on it by Sable
 * within the frame's range) or, on none of them, held in the world's own frame riding the ship's deck, or on a loose rock the ship holds, or why it has none; then one walk taken now, timed: the block entities it saw, how many the hidden tag took,
 * the rows kept and cut at {@link GridRows#CAP}, what the player is listed once {@code GridGatherEvent}'s listeners have had the rows
 * ({@link GridCensus#gather}, which reads the walk just taken), and the kept rows counted by block. Off any ship, the grid is a station
 * still standing in the world (Grid part 1b): the heart line names it, its heart's block and how far off it is against
 * {@code station.range}, and the walk line says how many blocks the fill from its heart reached against the heart's limit, and how many
 * carriers ({@code #void_reclaimer:grid_carriers}) the walk followed past them (Grid part 2a: none unless the fill met its limit). Then the
 * helper drones (Grid part 3, {@link GridDrones}): those the drone index holds that are linked to the grid, loaded or not, with the links
 * that put them there, and the others, with theirs. Then the relays (Grid part 4, {@link RelayGrids}): the lit ones aboard a ship, reached
 * or not, and the far grids the Control tab lists. Shown with no grid too. Reads only: the walk reads loaded chunks, as every ask does, and loads nothing.
 */
public final class GridReadout {
    /** The most block ids the "Kept, by block" line names; the rest are counted. */
    static final int NAMED = 12;

    private GridReadout() {}

    /** The readout for a player online. Server thread only, as the census is. */
    public static List<String> lines(ServerPlayer player) {
        String name = player.getGameProfile().getName();
        List<String> lines = new ArrayList<>();
        Grids.GridRef grid = Grids.of(player);
        if (grid == null) {
            lines.add(name + "'s grid: none, " + whyNone(player));
            lines.addAll(relays(player, null));
            return lines;
        }
        StationHeart heart = grid.heart();
        lines.add(name + "'s grid: " + (heart == null ? ship(grid.ship()) + ", " + how(player, grid.ship()) : heart(player, heart)));
        long start = System.nanoTime();
        GridCensus.Look look = heart == null ? GridCensus.of(grid.level(), grid.ship(), 0) : GridCensus.of(grid.level(), heart, 0);
        double ms = (System.nanoTime() - start) / 1.0e6;
        GridRows.Rows rows = look.rows();
        int kept = rows.rows().size();
        String what = heart == null ? "its own, those of the rocks it holds and of the ships its Mag Clamps hold, loaded chunks only"
                : "in " + look.reached() + " blocks reached from its heart, at most " + heart.maxBlocks() + ", and " + look.carriers()
                        + " carriers and joined places walked past them" + (look.carriersCut() ? ", cut at " + CarrierWalk.LIMIT : "") + ", loaded chunks only";
        lines.add(String.format(Locale.ROOT, "Walked now in %.2f ms: %d block entities seen (%s), %d hidden", ms, look.seen(), what,
                look.seen() - kept - rows.cut()));
        lines.add("Rows: " + kept + " kept, " + rows.cut() + " cut (at most " + GridRows.CAP + ")");
        GridCensus.Gathered gathered = GridCensus.gather(player, grid);
        lines.add("After GridGatherEvent: " + gathered.rows().size() + " rows listed to " + name + " (" + look.listed().size()
                + " before its listeners), " + gathered.cut() + " cut");
        if (kept > 0) {
            lines.add("Kept, by block: " + byBlock(rows));
        }
        lines.addAll(drones(player.server, GridDrones.walk(grid)));
        lines.addAll(relays(player, grid.ship() == null ? null : grid.ship().getUniqueId()));
        return lines;
    }

    /**
     * The relay lines (Grid part 4, {@link RelayGrids}): every lit relay aboard a ship, in every level, and whether the body's signal
     * reaches it (with its strength), then the far grids the Control tab lists, each with its ship, loaded or not, and its rows kept and
     * cut. The signal is read once.
     */
    static List<String> relays(ServerPlayer player, @javax.annotation.Nullable java.util.UUID own) {
        Signal.FromBody signal = Signal.fromBody(player);
        List<String> lines = new ArrayList<>();
        List<String> relays = new ArrayList<>();
        int lit = 0;
        for (net.minecraft.server.level.ServerLevel level : player.server.getAllLevels()) {
            if (!level.hasData(ModAttachments.RELAYS)) {
                continue;
            }
            for (RelayList.Entry entry : Relays.of(level).relays()) {
                if (!entry.lit() || entry.ship().isEmpty()) {
                    continue;
                }
                lit++;
                if (relays.size() < NAMED) {
                    var reading = signal.at(level.dimension(), entry.position());
                    relays.add("  relay " + entry.id().toString().substring(0, 8) + " on ship " + entry.ship().get().toString().substring(0, 8)
                            + " at " + RelayGrids.place(entry) + " in " + level.dimension().location()
                            + (reading.reachable() ? String.format(Locale.ROOT, ", reached at %.0f%%", reading.strength() * 100) : ", not reached")
                            + (entry.ship().get().equals(own) ? ", the player's own grid" : ""));
                }
            }
        }
        lines.add("Relays: " + lit + " lit aboard a ship" + (lit > NAMED ? ", the first " + NAMED + " named" : ""));
        lines.addAll(relays);
        List<RelayGrids.Listed> far = ControlRows.relayRows(player, signal);
        lines.add("Far grids listed: " + far.size() + " (at most " + RelayGrids.MOST_GRIDS + ", " + RelayGrids.MOST_ROWS + " rows each)");
        for (RelayGrids.Listed grid : far) {
            lines.add("  " + (grid.grid().loaded() ? "ship " : "ship not loaded ") + grid.grid().via().ship().toString().substring(0, 8)
                    + " \"" + grid.grid().name() + "\" by relay " + grid.grid().via().relay().id().toString().substring(0, 8)
                    + (grid.grid().loaded() ? ": " + grid.rows().size() + " rows kept, " + grid.cut() + " cut" : ": a header alone, nothing loaded"));
        }
        return lines;
    }

    /**
     * The drone lines (Grid part 3, {@link GridDrones}): how many drones of the world's index are linked to the grid, loaded or not, and how
     * many are not; then each, at most {@link #NAMED} of each kind, in (with the links that put it there) and out (with its links, the loaded
     * ones first).
     */
    static List<String> drones(net.minecraft.server.MinecraftServer server, List<GridDrones.Found> walked) {
        List<GridDrones.Found> in = walked.stream().filter(GridDrones.Found::linked).toList();
        // The loaded ones first: drones left unloaded far off (another test's, an old save's) must not push the ones here past the names.
        List<GridDrones.Found> out = walked.stream().filter(found -> !found.linked())
                .sorted(java.util.Comparator.comparing((GridDrones.Found found) -> !found.loaded())).toList();
        long loaded = in.stream().filter(GridDrones.Found::loaded).count();
        List<String> lines = new ArrayList<>();
        lines.add("Drones: " + in.size() + " linked here (" + loaded + " loaded, " + (in.size() - loaded) + " not loaded), " + out.size()
                + " others in the drone index" + (in.size() > GridDronesPayload.MOST ? ", " + (in.size() - GridDronesPayload.MOST) + " past the cap of " + GridDronesPayload.MOST : ""));
        for (int i = 0; i < Math.min(NAMED, in.size()); i++) {
            GridDrones.Found found = in.get(i);
            lines.add("  in: " + drone(server, found) + ", by " + kinds(found, true));
        }
        if (in.size() > NAMED) {
            lines.add("  and " + (in.size() - NAMED) + " more in");
        }
        for (int i = 0; i < Math.min(NAMED, out.size()); i++) {
            GridDrones.Found found = out.get(i);
            lines.add("  out: " + drone(server, found) + ", " + (found.links().isEmpty() ? "no links" : "links elsewhere: " + kinds(found, false)));
        }
        if (out.size() > NAMED) {
            lines.add("  and " + (out.size() - NAMED) + " more out");
        }
        return lines;
    }

    private static String drone(net.minecraft.server.MinecraftServer server, GridDrones.Found found) {
        BlockPos at = found.place().pos();
        String owner = found.row().owner().map(id -> " of " + GridDrones.ownerName(server, id)).orElse(", no owner");
        return "drone " + found.row().drone().toString().substring(0, 8) + owner + String.format(Locale.ROOT, ", %s %d %d %d in %s",
                found.loaded() ? "loaded at" : "not loaded, last at", at.getX(), at.getY(), at.getZ(), found.place().dimension().location());
    }

    /** The kinds of {@code found}'s links into the grid ({@code here}) or all of them, each with its block. */
    private static String kinds(GridDrones.Found found, boolean here) {
        List<String> named = new ArrayList<>();
        for (GridDronesPayload.Link link : found.links()) {
            if (!here || link.here()) {
                named.add(link.kind() + " " + link.pos().getX() + " " + link.pos().getY() + " " + link.pos().getZ());
            }
        }
        return String.join(", ", named);
    }

    /** A ship as the debug commands print one: the first eight characters of its id, its name if it has one, and where it is. */
    static String ship(SubLevel ship) {
        Vec3 at = new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z());
        return "ship " + ship.getUniqueId().toString().substring(0, 8) + (ship.getName() == null ? "" : " \"" + ship.getName() + "\"")
                + String.format(Locale.ROOT, " at %.1f %.1f %.1f", at.x, at.y, at.z);
    }

    /**
     * The heart line of a station still standing in the world: its name, its heart's block id and place, and how far the player is from
     * the heart's centre against {@code station.range}.
     */
    static String heart(ServerPlayer player, StationHeart heart) {
        String block = heart instanceof BlockEntity entity ? BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).toString()
                : heart.getClass().getSimpleName();
        BlockPos at = heart.getBlockPos();
        return String.format(Locale.ROOT, "station \"%s\" standing in the world, its heart a %s at %d %d %d, %.1f blocks off (a station's range is %.1f)",
                heart.stationName(), block, at.getX(), at.getY(), at.getZ(), heart.worldSpot().distanceTo(player.position()), Config.STATION_RANGE.get());
    }

    /**
     * Which of {@link Aboard#shipOf}'s ways gave {@code player} the ship {@code ship}, in its order, or, on none of them, the deck it rides
     * held in the world's own frame ({@link Holds#vesselOf}), or the loose rock it is on that the ship holds ({@link Grids#rockUnder},
     * {@link Grids#holderOf}).
     */
    static String how(ServerPlayer player, SubLevel ship) {
        Hold hold = Holds.of(player);
        if (hold != null && !Holds.isWorld(hold.ship) && Holds.ship(player.level(), hold.ship) == ship) {
            return "held in its frame";
        }
        if (player.getVehicle() instanceof HelmSeat) {
            return "seated at its Helm";
        }
        ServerSubLevel rock = Grids.rockUnder(player);
        if (rock != null) {
            return "on " + ship(rock) + ", a loose rock it holds by an Asteroid Tug or a Mag Clamp";
        }
        SubLevel aboard = Aboard.shipOf(player);
        if (!Grids.isGridShip(aboard)) {
            return "held in the world's own frame, riding its deck (" + (aboard == null ? "on no ship by flight's rule"
                    : "flight's rule puts it on " + ship(aboard) + ", " + (aboard.isRemoved() ? "removed" : "a loose rock") + ", which is no grid") + ")";
        }
        return String.format(Locale.ROOT, "Sable counts it as on the ship, %.1f blocks off (the frame's range is %.1f)",
                Aboard.distance(ship.boundingBox(), player.position()), Config.SHIP_FRAME_RANGE.get());
    }

    /**
     * Why {@code player} has no grid: on a removed ship or a loose rock no ship holds (riding one's deck held in the world's frame too, when
     * flight's rule gives no ship that can be a grid), or held in no ship's frame, at no Helm and counted on no ship
     * within range; and no station standing in the world within {@code station.range}.
     */
    static String whyNone(ServerPlayer player) {
        return onNoShip(player) + String.format(Locale.ROOT, ", and no station stands in the world within %.1f blocks", Config.STATION_RANGE.get());
    }

    private static String onNoShip(ServerPlayer player) {
        SubLevel on = Aboard.shipOf(player);
        SubLevel deck = Grids.isGridShip(on) ? null : Holds.vesselOf(player);
        if (deck != null) {
            on = deck;
        }
        if (on != null && on.isRemoved()) {
            return "the ship it is on (" + ship(on) + ") is removed";
        }
        if (on instanceof ServerSubLevel server && RockJoints.isRock(server)) {
            return "it is on a loose rock (" + ship(on) + ") no ship holds now, which is no grid";
        }
        Hold hold = Holds.of(player);
        String held = hold == null ? "held in no frame" : Holds.isWorld(hold.ship) ? "held in the world's own frame" : "held in the frame of a ship not loaded";
        SubLevel tracked = Aboard.trackedBy.apply(player);
        String sable = tracked == null ? "Sable counts it as on no ship"
                : String.format(Locale.ROOT, "Sable counts it as on %s, %.1f blocks off, past the frame's range of %.1f", ship(tracked),
                        Aboard.distance(tracked.boundingBox(), player.position()), Config.SHIP_FRAME_RANGE.get());
        String seat = player.getVehicle() instanceof HelmSeat ? "seated at a Helm on no ship" : "at no Helm";
        return held + ", " + seat + ", " + sable;
    }

    /** The kept rows counted by block, in row order, the first {@link #NAMED} ids named and the rest counted. */
    static String byBlock(GridRows.Rows rows) {
        Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
        rows.rows().forEach(row -> counts.merge(row.block(), 1, Integer::sum));
        List<String> named = new ArrayList<>();
        int more = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : counts.entrySet()) {
            if (named.size() < NAMED) {
                named.add(entry.getValue() + " " + entry.getKey());
            } else {
                more++;
            }
        }
        return String.join(", ", named) + (more == 0 ? "" : ", and " + more + " more blocks");
    }
}
