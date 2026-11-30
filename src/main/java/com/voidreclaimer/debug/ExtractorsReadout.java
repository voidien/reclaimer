package com.voidreclaimer.debug;

import com.voidreclaimer.blackhole.ExtractorReading;
import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import com.voidreclaimer.blackhole.MatterExtractors;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug extractor} (black holes Phase 6): every Matter Extractor loaded in a level, nearest first, read as it is now,
 * the same facts its CC peripheral gives in one place: the ship it is on, whether it is formed, its power, what its last pass read (working
 * with its standing, depth, black hole, share and rate, or what stops it), what its output holds and what waits, its dust store and the
 * part of a roll it carries. Read only. An extractor shows once its own tick has run (once a second after it loads).
 */
public final class ExtractorsReadout {
    private ExtractorsReadout() {}

    /** One extractor as read now; {@code ship} null when it is on no ship, blank when the ship has no name. */
    public record Row(@Nullable String ship, BlockPos at, double distance, boolean formed, long energy, long capacity, ExtractorReading reading,
                      int slotsUsed, int slots, int items, int waiting, Map<ResourceLocation, Float> dust, double carried) {
    }

    /** The lines for every extractor loaded in {@code level}, nearest to {@code from} first, at most {@code most} of them. */
    public static List<String> lines(ServerLevel level, Vec3 from, int most) {
        List<Row> rows = new ArrayList<>();
        for (MatterExtractorBlockEntity extractor : MatterExtractors.loaded(level)) {
            BlockPos at = extractor.getBlockPos();
            ServerSubLevel ship = Ships.shipAt(level, at);
            int used = 0;
            int items = 0;
            for (int slot = 0; slot < extractor.inventory().getSlots(); slot++) {
                ItemStack stack = extractor.inventory().getStackInSlot(slot);
                used += stack.isEmpty() ? 0 : 1;
                items += stack.getCount();
            }
            rows.add(new Row(ship == null ? null : ship.getName() == null ? "" : ship.getName(), at, Ships.worldCentre(level, at).distanceTo(from),
                    extractor.formed(), extractor.energy().getEnergyStored(), extractor.energy().getMaxEnergyStored(), extractor.reading(), used,
                    extractor.inventory().getSlots(), items, extractor.waiting().stream().mapToInt(ItemStack::getCount).sum(),
                    extractor.dust().amounts(), extractor.carriedRolls()));
        }
        return format(rows, most);
    }

    /** The lines for {@code rows}, nearest first, at most {@code most} rows and a line saying how many more there are. */
    static List<String> format(List<Row> rows, int most) {
        if (rows.isEmpty()) {
            return List.of("No Matter Extractor is loaded in this level (one shows a second after it loads)");
        }
        List<String> lines = new ArrayList<>();
        lines.add(rows.size() + (rows.size() == 1 ? " Matter Extractor" : " Matter Extractors") + " loaded in this level, nearest first");
        List<Row> sorted = rows.stream().sorted(Comparator.comparingDouble(Row::distance)).toList();
        sorted.stream().limit(Math.max(0, most)).forEach(row -> lines.add("  " + line(row)));
        if (sorted.size() > most) {
            lines.add("  and " + (sorted.size() - most) + " more, farther off");
        }
        return lines;
    }

    static String line(Row row) {
        StringBuilder text = new StringBuilder();
        text.append(row.ship() == null ? "on no ship" : row.ship().isBlank() ? "an unnamed ship" : row.ship());
        text.append(": extractor at ").append(row.at().toShortString()).append(", ").append(ClampsReadout.number(row.distance()))
                .append(" blocks away, ").append(row.formed() ? "formed" : "not formed").append(", ").append(row.energy()).append(" of ")
                .append(row.capacity()).append(" FE: ").append(reading(row.reading())).append("; output ").append(row.slotsUsed()).append(" of ")
                .append(row.slots()).append(" slots, ").append(row.items()).append(row.items() == 1 ? " item, " : " items, ")
                .append(row.waiting()).append(" waiting; dust ").append(dust(row.dust())).append("; carries ")
                .append(String.format(Locale.ROOT, "%.3f", row.carried())).append(" of a roll");
        return text.toString();
    }

    /** What its last pass read, in words: working with where it stands and what it earns, or what stops it. */
    static String reading(ExtractorReading reading) {
        if (!reading.working()) {
            String why = reading.why().name().toLowerCase(Locale.ROOT).replace('_', ' ');
            return Double.isNaN(reading.depth()) ? "stopped, " + why
                    : "stopped, " + why + " (" + standing(reading) + ")";
        }
        return "working (" + standing(reading) + ", a share of " + String.format(Locale.ROOT, "%.3f", reading.share()) + " with "
                + reading.sharing() + " working there, " + String.format(Locale.ROOT, "%.2f", reading.rollsPerMinute()) + " rolls a minute)";
    }

    private static String standing(ExtractorReading reading) {
        return reading.standing().name().toLowerCase(Locale.ROOT).replace('_', ' ') + ", " + ClampsReadout.number(reading.depth())
                + " into a working band of " + ClampsReadout.number(reading.workingBand()) + ", black hole " + reading.hole();
    }

    /** Its dust store, kind by kind in id order, or "none". */
    static String dust(Map<ResourceLocation, Float> dust) {
        if (dust.isEmpty()) {
            return "none";
        }
        List<String> parts = new ArrayList<>();
        new TreeMap<>(dust).forEach((kind, amount) -> parts.add(kind + " " + (amount == Math.rint(amount) ? Long.toString((long) (float) amount) : String.format(Locale.ROOT, "%.2f", amount))));
        return String.join(", ", parts);
    }
}
