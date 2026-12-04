package com.voidreclaimer.control;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * The Control Panel's rows of one grid, from the block entities a census saw: the hidden ones dropped first ({@code
 * #void_reclaimer:control_panel_hidden}, so a hull of wired plates never takes a row a machine needs), the rest put in one stable order,
 * by block id and then by place (height, then north to south, then west to east), and cut at a cap, counting what the cap cut (the owner's
 * answers {@code n1203g-cp2-*}: every block entity takes a row but a datapack tag of hidden ones, 256 rows a grid). Pure.
 */
public final class GridRows {
    /** The most rows one grid lists (the owner's answer of 2026-12-03, {@code cp-grid-cap}). */
    public static final int CAP = 256;

    /** The order rows are listed in: by block id, then by place, bottom up, north to south, west to east. */
    public static final Comparator<Row> ORDER = Comparator.comparing((Row row) -> row.block().toString())
            .thenComparingInt(row -> row.pos().getY()).thenComparingInt(row -> row.pos().getZ()).thenComparingInt(row -> row.pos().getX());

    private GridRows() {}

    /** One block entity of a grid: its place (in the ship's own plot for a ship) and its block's id. */
    public record Row(BlockPos pos, ResourceLocation block) {
        public Row {
            pos = pos.immutable();
        }
    }

    /** What a grid lists: at most the cap's rows, in {@link #ORDER}, and how many more the cap cut. */
    public record Rows(List<Row> rows, int cut) {
        public static final Rows NONE = new Rows(List.of(), 0);

        public Rows {
            rows = List.copyOf(rows);
        }
    }

    /** {@code seen} without the rows {@code hidden} says, in {@link #ORDER}, cut at {@code cap} rows. */
    public static Rows of(Iterable<Row> seen, Predicate<Row> hidden, int cap) {
        return cut(sorted(seen, hidden), cap);
    }

    /** {@code seen} without the rows {@code hidden} says, in {@link #ORDER}, uncut: a new list. */
    public static List<Row> sorted(Iterable<Row> seen, Predicate<Row> hidden) {
        List<Row> shown = new ArrayList<>();
        for (Row row : seen) {
            if (!hidden.test(row)) {
                shown.add(row);
            }
        }
        shown.sort(ORDER);
        return shown;
    }

    /**
     * Each of {@code groups} without the rows {@code hidden} says, each group in {@link #ORDER}, the groups one after another in the
     * order given: a new list. A grid's own rows come first and each ship a Mag Clamp of its holds after, so a cap cuts a held ship's rows
     * before the holder's own (row {@code n1203s-grid-clamped-ship-cap}).
     */
    public static List<Row> sortedGroups(List<? extends Iterable<Row>> groups, Predicate<Row> hidden) {
        List<Row> shown = new ArrayList<>();
        for (Iterable<Row> group : groups) {
            shown.addAll(sorted(group, hidden));
        }
        return shown;
    }

    /** The first {@code cap} of {@code shown}, kept in their order, and how many more the cap cut. */
    public static Rows cut(List<Row> shown, int cap) {
        int kept = Math.min(shown.size(), Math.max(0, cap));
        return new Rows(shown.subList(0, kept), shown.size() - kept);
    }
}
