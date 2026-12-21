package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.station.PagedChestMenu;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationHeart;
import com.voidreclaimer.station.StationList;
import com.voidreclaimer.station.Stations;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug stations} (the owner's yes to idea i124): every station of a level, nearest first. A loaded heart
 * is read as it is now: which block it is, its blocks against the most it assembles, its Replicator speed, who is marked it (its
 * builder and the players they shared it with, or everyone when it has none) and its chest. A
 * station whose chunk has unloaded is given as the level's list last saw it.
 */
public final class StationsReadout {
    private StationsReadout() {}

    private record Row(double distance, String text) {}

    public static List<String> lines(ServerLevel level, Vec3 from) {
        double range = Config.STATION_RANGE.get();
        List<Row> rows = new ArrayList<>();
        Set<UUID> live = new HashSet<>();
        for (StationHeart heart : Stations.hearts(level)) {
            live.add(heart.id());
            double distance = heart.worldSpot().distanceTo(from);
            rows.add(new Row(distance, heart.stationName() + ": " + kind(heart) + ", " + size(level, heart) + ", Replicator x" + number(heart.replicatorSpeed())
                    + ", " + seenBy(level, heart) + chest(heart) + loaded(level, heart) + ", " + away(distance, range)));
        }
        for (StationList.Entry entry : level.getData(ModAttachments.STATIONS).stations()) {
            if (!live.contains(entry.id())) {
                double distance = entry.position().distanceTo(from);
                rows.add(new Row(distance, entry.name() + ": out of sight, as last seen: " + (entry.assembled() ? "assembled" : "not assembled") + ", Replicator x"
                        + number(entry.replicatorSpeed()) + ", " + away(distance, range)));
            }
        }
        if (rows.isEmpty()) {
            return List.of("No stations in this level");
        }
        rows.sort(Comparator.comparingDouble(Row::distance));
        List<String> lines = new ArrayList<>();
        lines.add(rows.size() + (rows.size() == 1 ? " station" : " stations") + ", nearest first (a station's perks reach " + number(range) + " blocks)");
        rows.forEach(row -> lines.add("  " + row.text()));
        return lines;
    }

    /** The chunks a Station Core keeps loaded with nobody near ({@code StationChunks}) and for how many of its drones, or nothing for a heart that keeps none. */
    private static String loaded(ServerLevel level, StationHeart heart) {
        int chunks = com.voidreclaimer.station.StationChunks.held(level, heart.id()).size();
        int drones = com.voidreclaimer.station.StationChunks.keptDrones(level, heart.id()).size();
        return chunks == 0 ? "" : ", keeps " + chunks + (chunks == 1 ? " chunk" : " chunks") + " loaded"
                + (drones == 0 ? "" : " for itself and " + drones + (drones == 1 ? " drone" : " drones"));
    }

    /** The heart's block, by its id: an addon's heart reads as its own. */
    private static String kind(StationHeart heart) {
        return heart instanceof BlockEntity entity ? BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).toString() : heart.getClass().getSimpleName();
    }

    private static String size(ServerLevel level, StationHeart heart) {
        var ship = heart.ship();
        return ship == null ? "not assembled (up to " + heart.maxBlocks() + " blocks)"
                : StationAssembly.blocksOf(level, ship).size() + " of " + heart.maxBlocks() + " blocks";
    }

    /** Who is marked the station: everyone when it has no builder, else its builder and the players they shared it with. */
    private static String seenBy(ServerLevel level, StationHeart heart) {
        UUID owner = heart.owner();
        if (owner == null) {
            return "marked to everyone (no builder)";
        }
        List<String> names = new ArrayList<>();
        names.add(com.voidreclaimer.station.StationShares.name(level.getServer(), owner) + " (builder)");
        heart.sharedWith().forEach(player -> names.add(com.voidreclaimer.station.StationShares.name(level.getServer(), player)));
        return "marked to " + String.join(", ", names);
    }

    private static String chest(StationHeart heart) {
        return heart instanceof PagedChestMenu.Host host ? ", chest " + host.chestSlots() + " of " + host.chest().getSlots() + " slots open" : "";
    }

    private static String away(double distance, double range) {
        return number(distance) + " blocks away" + (distance <= range ? " (in reach)" : "");
    }

    private static String number(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : String.format(Locale.ROOT, "%.1f", value);
    }
}
