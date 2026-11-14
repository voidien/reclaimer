package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug clamp} (idea i111): every Docking Clamp loaded in a level, nearest first, read as it is now: whether it sits on a ship,
 * what it last did, whether it is powered and its face clear, and what it holds, with a check that each block it holds lies in its own ship's plot. A
 * station's positions are plot coordinates and the world's are other numbers, the commonest mix-up of the ship code (i109): a held block outside the plot
 * is one the clamp could not let go.
 */
public final class ClampsReadout {
    private ClampsReadout() {}

    /**
     * What one clamp says, as plain values, so the words are tested without a game.
     *
     * @param ship           the ship the clamp sits on: its name, "" when it has none, null when it is on no ship
     * @param holds          the docked vessel's name, "" when it has none, null when the clamp holds nothing
     * @param held           how many blocks it holds
     * @param heldInPlot     how many of them lie in its own ship's plot
     */
    public record Row(@Nullable String ship, BlockPos at, String facing, double distance, boolean powered, boolean faceClear, Status status,
                      @Nullable String holds, int held, int heldInPlot, boolean letsGoWithPower) {
    }

    public static List<String> lines(ServerLevel level, Vec3 from) {
        List<Row> rows = new ArrayList<>();
        for (DockingClampBlockEntity clamp : DockingClampBlockEntity.loaded(level)) {
            BlockPos at = clamp.getBlockPos();
            ServerSubLevel ship = Ships.shipAt(level, at);
            List<BlockPos> held = clamp.dockedBlocks();
            int inPlot = 0;
            for (BlockPos block : held) {
                if (ship != null && Ships.shipAt(level, block) == ship) {
                    inPlot++;
                }
            }
            String name = ship == null ? null : ship.getName() == null ? "" : ship.getName();
            rows.add(new Row(name, at, clamp.getBlockState().getValue(DockingClampBlock.FACING).getName(), Ships.worldCentre(level, at).distanceTo(from),
                    level.hasNeighborSignal(at), level.getBlockState(clamp.front()).isAir(), clamp.keptRock() != null ? Status.KEPT : clamp.status(), clamp.isDocked() ? clamp.dockedName() : null,
                    held.size(), inPlot, clamp.letsGoWithPower()));
        }
        return format(rows);
    }

    /** The lines for {@code rows}, nearest first. */
    static List<String> format(List<Row> rows) {
        if (rows.isEmpty()) {
            return List.of("No Docking Clamp is loaded in this level");
        }
        List<String> lines = new ArrayList<>();
        lines.add(rows.size() + (rows.size() == 1 ? " Docking Clamp" : " Docking Clamps") + " loaded in this level, nearest first");
        rows.stream().sorted(Comparator.comparingDouble(Row::distance)).forEach(row -> lines.add("  " + line(row)));
        return lines;
    }

    static String line(Row row) {
        StringBuilder text = new StringBuilder();
        text.append(row.ship() == null ? "on no ship" : row.ship().isBlank() ? "an unnamed ship" : row.ship());
        text.append(": clamp at ").append(row.at().toShortString()).append(" facing ").append(row.facing()).append(", ")
                .append(number(row.distance())).append(" blocks away, ").append(row.powered() ? "powered" : "unpowered")
                .append(", face ").append(row.faceClear() ? "clear" : "taken").append(": ");
        if (row.holds() == null) {
            // A kept rock is no docked vessel: the clamp holds it by a joint, as a ship of its own.
            return row.status() == Status.KEPT ? text.append(words(row.status())).toString()
                    : text.append("empty (").append(words(row.status())).append(")").toString();
        }
        text.append("holds ").append(row.holds().isBlank() ? "an unnamed vessel" : "\"" + row.holds() + "\"").append(", ")
                .append(row.held()).append(row.held() == 1 ? " block" : " blocks");
        if (row.heldInPlot() == row.held()) {
            text.append(", all in its ship's plot");
        } else {
            text.append(", ").append(row.held() - row.heldInPlot()).append(" OUTSIDE its ship's plot");
        }
        return text.append(", lets go ").append(row.letsGoWithPower() ? "when its power goes" : "on use").toString();
    }

    /** What a clamp's last answer says, in words. */
    static String words(Status status) {
        return switch (status) {
            case IDLE -> "idle";
            case NOT_ON_SHIP -> "on no ship, so it cannot dock";
            case NO_VISITOR -> "no visitor in front of it";
            case MISALIGNED -> "turned a ship away: not lined up";
            case BLOCKED -> "turned a ship away: its face or a landing cell is taken";
            case DOCKED -> "docked";
            case KEPT -> "keeps a rock as a ship, held by a joint";
            case LOST -> "lost the rock it kept: it drifted off while not loaded";
            case RELEASED -> "let its ship go";
            case EMPTY -> "nothing held to let go";
            case FAILED -> "failed";
        };
    }

    static String number(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : String.format(Locale.ROOT, "%.1f", value);
    }
}
