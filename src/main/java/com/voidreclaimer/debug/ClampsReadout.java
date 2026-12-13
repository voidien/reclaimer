package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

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
     * @param why            when the clamp answers "no visitor": how far off the nearest vessel is ({@link #why}), null when there is nothing to add
     */
    public record Row(@Nullable String ship, BlockPos at, String facing, double distance, boolean powered, boolean faceClear, Status status,
                      @Nullable String holds, int held, int heldInPlot, boolean letsGoWithPower, @Nullable String why, boolean heldOff) {
        /** A row of a clamp not held off after a release by hand. */
        public Row(@Nullable String ship, BlockPos at, String facing, double distance, boolean powered, boolean faceClear, Status status,
                   @Nullable String holds, int held, int heldInPlot, boolean letsGoWithPower, @Nullable String why) {
            this(ship, at, facing, distance, powered, faceClear, status, holds, held, heldInPlot, letsGoWithPower, why, false);
        }

    }

    /** How far off a vessel still gets a direction in {@link #why}: beyond it only the distance is said. */
    static final double NEAR = 8.0;
    /** The vessels looked at: a ship whose centre is further than this from the clamp's face is not searched (idea t1122b-clamp-no-visitor-why). */
    private static final double SEARCH = 256.0;
    static final String NO_OTHER_VESSEL = "no other vessel is loaded";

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
            Status status = clamp.keptRock() != null ? Status.KEPT : clamp.status();
            rows.add(new Row(name, at, clamp.getBlockState().getValue(DockingClampBlock.FACING).getName(), Ships.worldCentre(level, at).distanceTo(from),
                    level.hasNeighborSignal(at), level.getBlockState(clamp.front()).isAir(), status, clamp.isDocked() ? clamp.dockedName() : null,
                    held.size(), inPlot, clamp.letsGoWithPower(), status == Status.NO_VISITOR ? whyNoVisitor(level, clamp, ship) : null,
                    clamp.heldOff()));
        }
        return format(rows);
    }

    /**
     * Where the nearest other vessel's nearest block lies from the cell in front of {@code clamp}, in the clamp's own ship's axes, said in words
     * ({@link #why}); null when the clamp is on no ship. A clamp that answers "no visitor" says only that, and a vessel 0.7 of a block too high
     * looks the same as none at all.
     */
    @Nullable
    static String whyNoVisitor(ServerLevel level, DockingClampBlockEntity clamp, @Nullable ServerSubLevel station) {
        if (station == null) {
            return null;
        }
        Vec3 point = station.logicalPose().transformPosition(Vec3.atCenterOf(clamp.front()));
        ServerSubLevel nearest = null;
        Vec3 nearestAt = null;
        double best = Double.MAX_VALUE;
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (ship == station || ship.isRemoved() || ship.logicalPose().position().distance(point.x, point.y, point.z) > SEARCH) {
                continue;
            }
            for (BlockPos block : StationAssembly.blocksOf(level, ship)) {
                Vec3 world = ship.logicalPose().transformPosition(Vec3.atCenterOf(block));
                double distance = world.distanceToSqr(point);
                if (distance < best) {
                    best = distance;
                    nearest = ship;
                    nearestAt = world;
                }
            }
        }
        if (nearest == null) {
            return NO_OTHER_VESSEL;
        }
        Vector3d inStation = new Quaterniond(station.logicalPose().orientation()).conjugate().transform(
                new Vector3d(nearestAt.x - point.x, nearestAt.y - point.y, nearestAt.z - point.z));
        return why(nearest.getName(), inStation.x, inStation.y, inStation.z);
    }

    /**
     * What the nearest vessel's nearest block is, from the cell in front of a clamp that found no visitor: its offset in the clamp's ship's
     * axes (east, up and south being plus), in words, largest first, with the distance; only the distance beyond {@link #NEAR} blocks.
     */
    static String why(@Nullable String name, double east, double up, double south) {
        String vessel = name == null || name.isBlank() ? "an unnamed vessel" : "\"" + name + "\"";
        double away = Math.sqrt(east * east + up * up + south * south);
        if (away > NEAR) {
            return "the nearest vessel, " + vessel + ", is " + number(away) + " blocks off";
        }
        record Axis(double size, String word) {}
        List<Axis> axes = new ArrayList<>(List.of(new Axis(Math.abs(east), east > 0 ? "east" : "west"), new Axis(Math.abs(up), up > 0 ? "above" : "below"),
                new Axis(Math.abs(south), south > 0 ? "south" : "north")));
        axes.sort(Comparator.<Axis>comparingDouble(Axis::size).reversed());
        List<String> parts = new ArrayList<>();
        String last = "";
        for (Axis axis : axes) {
            if (axis.size() >= 0.05) {
                parts.add(number(axis.size()) + " " + axis.word());
                last = axis.word();
            }
        }
        // "0.7 above the cell", "2 south of the cell".
        String where = parts.isEmpty() ? "in" : andList(parts) + (last.equals("above") || last.equals("below") ? "" : " of");
        return "the nearest vessel, " + vessel + ", has a block " + where + " the cell in front of the clamp, " + number(away) + " blocks off";
    }

    private static String andList(List<String> parts) {
        return parts.size() < 2 ? String.join("", parts) : String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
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
                    : text.append("empty (").append(words(row.status())).append(row.why() == null ? "" : ": " + row.why()).append(")")
                    .append(row.heldOff() ? ", HELD OFF since a release by hand: its power takes no vessel until it goes off or the face is clear" : "")
                    .toString();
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
