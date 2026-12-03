package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.control.GridRows;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug grid [player]}: what the Control Panel's grid walk finds for a player ({@code control/Grids}, {@code control/GridCensus}).
 * Which grid it has and by which of {@link Aboard#shipOf}'s ways (held in the ship's frame, seated at its Helm, or counted on it by Sable
 * within the frame's range), or why it has none; then one walk taken now, timed: the block entities it saw, how many the hidden tag took,
 * the rows kept and cut at {@link GridRows#CAP}, what the player is listed once {@code GridGatherEvent}'s listeners have had the rows
 * ({@link GridCensus#gather}, which reads the walk just taken), and the kept rows counted by block. Later grid parts (a world station's heart, carriers,
 * drones, relays) add their lines here. Reads only: the walk reads loaded plot chunks, as every ask does, and loads nothing.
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
            return lines;
        }
        lines.add(name + "'s grid: " + ship(grid.ship()) + ", " + how(player, grid.ship()));
        long start = System.nanoTime();
        GridCensus.Look look = GridCensus.of(grid.level(), grid.ship(), 0);
        double ms = (System.nanoTime() - start) / 1.0e6;
        GridRows.Rows rows = look.rows();
        int kept = rows.rows().size();
        lines.add(String.format(Locale.ROOT, "Walked now in %.2f ms: %d block entities seen (its own and those of the rocks it holds, loaded chunks only), %d hidden",
                ms, look.seen(), look.seen() - kept - rows.cut()));
        lines.add("Rows: " + kept + " kept, " + rows.cut() + " cut (at most " + GridRows.CAP + ")");
        GridCensus.Gathered gathered = GridCensus.gather(player, grid);
        lines.add("After GridGatherEvent: " + gathered.rows().size() + " rows listed to " + name + " (" + look.listed().size()
                + " before its listeners), " + gathered.cut() + " cut");
        if (kept > 0) {
            lines.add("Kept, by block: " + byBlock(rows));
        }
        return lines;
    }

    /** A ship as the debug commands print one: the first eight characters of its id, its name if it has one, and where it is. */
    static String ship(SubLevel ship) {
        Vec3 at = new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z());
        return "ship " + ship.getUniqueId().toString().substring(0, 8) + (ship.getName() == null ? "" : " \"" + ship.getName() + "\"")
                + String.format(Locale.ROOT, " at %.1f %.1f %.1f", at.x, at.y, at.z);
    }

    /** Which of {@link Aboard#shipOf}'s ways gave {@code player} the ship {@code ship}, in its order. */
    static String how(ServerPlayer player, SubLevel ship) {
        Hold hold = Holds.of(player);
        if (hold != null && !Holds.isWorld(hold.ship) && Holds.ship(player.level(), hold.ship) == ship) {
            return "held in its frame";
        }
        if (player.getVehicle() instanceof HelmSeat) {
            return "seated at its Helm";
        }
        return String.format(Locale.ROOT, "Sable counts it as on the ship, %.1f blocks off (the frame's range is %.1f)",
                Aboard.distance(ship.boundingBox(), player.position()), Config.SHIP_FRAME_RANGE.get());
    }

    /** Why {@code player} has no grid: on a loose rock, or held in no ship's frame, at no Helm and counted on no ship within range. */
    static String whyNone(ServerPlayer player) {
        SubLevel on = Aboard.shipOf(player);
        if (on != null && on.isRemoved()) {
            return "the ship it is on (" + ship(on) + ") is removed";
        }
        if (on instanceof ServerSubLevel server && RockJoints.isRock(server)) {
            return "it is on a loose rock (" + ship(on) + "), and a rock is no grid";
        }
        Hold hold = Holds.of(player);
        String held = hold == null ? "held in no frame" : Holds.isWorld(hold.ship) ? "held in the world's own frame" : "held in the frame of a ship not loaded";
        SubLevel tracked = Aboard.trackedBy.apply(player);
        String sable = tracked == null ? "Sable counts it as on no ship"
                : String.format(Locale.ROOT, "Sable counts it as on %s, %.1f blocks off, past the frame's range of %.1f", ship(tracked),
                        Aboard.distance(tracked.boundingBox(), player.position()), Config.SHIP_FRAME_RANGE.get());
        String seat = player.getVehicle() instanceof HelmSeat ? "seated at a Helm on no ship" : "at no Helm";
        return held + ", " + seat + ", and " + sable;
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
