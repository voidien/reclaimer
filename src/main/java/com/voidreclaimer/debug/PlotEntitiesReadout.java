package com.voidreclaimer.debug;

import com.voidreclaimer.mixin.EntitySectionManagerAccessor;
import com.voidreclaimer.mixin.ServerLevelEntitiesAccessor;
import com.voidreclaimer.ship.motion.ShipSweeper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug plot entities [ship]} (row n1128o-debug-plot-entities): read only, every entity that stands in a vessel's
 * plot, with its type, its place in the plot and in the world, what it rides and what rides it. A plot's entity sections are not counted as
 * accessible, so no box search reaches them (a Create seat's entity stands there): they are read chunk by chunk, as
 * {@code blackhole.BlackHoleShips} reads them. Only the plot's loaded chunks are read; nothing is loaded for it.
 */
public final class PlotEntitiesReadout {
    /** At most this many entities are listed; the rest are counted. */
    static final int MAX_ROWS = 40;

    private PlotEntitiesReadout() {}

    /** One entity found in the plot: its type id, its entity id, where it stands in the plot and in the world, what it rides ("" for none). */
    public record Row(String type, int id, Vec3 plot, Vec3 world, String rides, List<String> carries) {}

    /** The entities standing in the loaded chunks of {@code ship}'s plot, in the order their sections give them. */
    public static List<Entity> entities(ServerLevel level, ServerSubLevel ship) {
        EntitySectionStorage<?> sections = ((EntitySectionManagerAccessor) ((ServerLevelEntitiesAccessor) level).void_reclaimer$entityManager())
                .void_reclaimer$sectionStorage();
        Set<Entity> found = new LinkedHashSet<>();
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            sections.getExistingSectionsInChunk(holder.getPos().toLong())
                    .forEach(section -> section.getEntities().forEach(entity -> found.add((Entity) entity)));
        }
        return List.copyOf(found);
    }

    /** The readout's lines for {@code ship}. */
    public static List<String> lines(ServerLevel level, ServerSubLevel ship) {
        List<Row> rows = new ArrayList<>();
        for (Entity entity : entities(level, ship)) {
            Vec3 at = entity.position();
            List<String> carries = entity.getPassengers().stream().map(PlotEntitiesReadout::who).toList();
            rows.add(new Row(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(), entity.getId(), at,
                    ship.logicalPose().transformPosition(at), entity.getVehicle() == null ? "" : who(entity.getVehicle()), carries));
        }
        return lines(ShipSweeper.name(ship), ship.getPlot().getLoadedChunks().size(), rows);
    }

    /** The lines for the rows read from a ship called {@code name} whose plot has {@code chunks} loaded chunks. */
    public static List<String> lines(String name, int chunks, List<Row> rows) {
        List<String> lines = new ArrayList<>();
        lines.add("Plot of " + name + ": " + rows.size() + (rows.size() == 1 ? " entity" : " entities") + " in its " + chunks
                + (chunks == 1 ? " loaded chunk" : " loaded chunks") + (rows.isEmpty() ? "" : " (place in the plot, then in the world)"));
        for (int i = 0; i < Math.min(rows.size(), MAX_ROWS); i++) {
            Row row = rows.get(i);
            lines.add("  " + row.type() + " #" + row.id() + " at " + at(row.plot()) + ", world " + at(row.world())
                    + (row.rides().isEmpty() ? "" : ", rides " + row.rides())
                    + (row.carries().isEmpty() ? "" : ", carries " + String.join(", ", row.carries())));
        }
        if (rows.size() > MAX_ROWS) {
            lines.add("  and " + (rows.size() - MAX_ROWS) + " more");
        }
        return lines;
    }

    private static String who(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()) + " #" + entity.getId();
    }

    private static String at(Vec3 pos) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", pos.x, pos.y, pos.z);
    }
}
