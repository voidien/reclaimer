package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * A grid's rows ({@link GridRows#of}), over seeded random grids: the same block entities in any order give the same rows, the rows kept
 * and cut add up to the ones not hidden, and a hidden one never takes a row the cap allows, however many there are.
 */
class GridRowsTest {
    private static final List<ResourceLocation> BLOCKS = List.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "gravity_generator"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "chest"), ResourceLocation.fromNamespaceAndPath("void_reclaimer", "wired_hull_plate"),
            ResourceLocation.fromNamespaceAndPath("create", "shaft"), ResourceLocation.fromNamespaceAndPath("void_reclaimer", "relay"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "barrel"));
    private static final Set<ResourceLocation> HIDDEN = Set.of(BLOCKS.get(2), BLOCKS.get(3));

    private static List<GridRows.Row> grid(Random random) {
        int count = random.nextInt(700);
        Set<BlockPos> taken = new HashSet<>();
        List<GridRows.Row> rows = new ArrayList<>();
        while (rows.size() < count) {
            BlockPos pos = new BlockPos(random.nextInt(40) - 20, random.nextInt(40) - 20, random.nextInt(40) - 20);
            if (taken.add(pos)) {
                rows.add(new GridRows.Row(pos, BLOCKS.get(random.nextInt(BLOCKS.size()))));
            }
        }
        return rows;
    }

    private static boolean hidden(GridRows.Row row) {
        return HIDDEN.contains(row.block());
    }

    @Test
    void theSameBlockEntitiesInAnyOrderGiveTheSameRows() {
        Random random = new Random(1203L);
        for (int run = 0; run < 200; run++) {
            List<GridRows.Row> seen = grid(random);
            int cap = random.nextInt(300);
            GridRows.Rows first = GridRows.of(seen, GridRowsTest::hidden, cap);
            List<GridRows.Row> shuffled = new ArrayList<>(seen);
            Collections.shuffle(shuffled, random);
            assertEquals(first, GridRows.of(shuffled, GridRowsTest::hidden, cap), "run " + run + ": another order of the same grid gave other rows");
            for (int at = 1; at < first.rows().size(); at++) {
                assertTrue(GridRows.ORDER.compare(first.rows().get(at - 1), first.rows().get(at)) < 0, "run " + run + ": rows out of order at " + at);
            }
        }
    }

    @Test
    void theRowsKeptAndCutAddUpToTheOnesNotHidden() {
        Random random = new Random(31203L);
        for (int run = 0; run < 200; run++) {
            List<GridRows.Row> seen = grid(random);
            int cap = random.nextInt(300);
            long shown = seen.stream().filter(row -> !hidden(row)).count();
            GridRows.Rows rows = GridRows.of(seen, GridRowsTest::hidden, cap);
            assertEquals(Math.min(shown, cap), rows.rows().size(), "run " + run + ": " + shown + " shown under a cap of " + cap);
            assertEquals(shown - rows.rows().size(), rows.cut(), "run " + run + ": the cut count is not the shown rows the cap left out");
        }
    }

    @Test
    void aHiddenBlockEntityNeverTakesARowTheCapAllows() {
        Random random = new Random(61203L);
        for (int run = 0; run < 200; run++) {
            List<GridRows.Row> seen = grid(random);
            GridRows.Rows rows = GridRows.of(seen, GridRowsTest::hidden, GridRows.CAP);
            assertTrue(rows.rows().stream().noneMatch(GridRowsTest::hidden), "run " + run + ": a hidden block entity took a row");
            long shown = seen.stream().filter(row -> !hidden(row)).count();
            assertEquals(Math.min(shown, GridRows.CAP), rows.rows().size(), "run " + run + ": hidden ones took rows from " + shown + " shown");
        }
    }

    /**
     * Rows in groups ({@link GridRows#sortedGroups}, a grid's own rows then each ship a Mag Clamp of its holds, row
     * {@code n1203s-grid-clamped-ship-cap}): each group is in order and whole before the next, so a cap at the holder's shown rows cuts
     * every held ship's row and none of the holder's.
     */
    @Test
    void theHoldersOwnRowsComeFirstAndTheCapCutsAHeldShipsRowsBeforeThem() {
        Random random = new Random(1204L);
        for (int run = 0; run < 200; run++) {
            List<GridRows.Row> own = grid(random);
            List<GridRows.Row> held = new ArrayList<>();
            for (GridRows.Row row : grid(random)) {
                held.add(new GridRows.Row(row.pos().offset(0, 0, 1000), row.block()));
            }
            List<GridRows.Row> ownShown = GridRows.sorted(own, GridRowsTest::hidden);
            List<GridRows.Row> heldShown = GridRows.sorted(held, GridRowsTest::hidden);
            List<GridRows.Row> shown = GridRows.sortedGroups(List.of(own, held), GridRowsTest::hidden);
            assertEquals(ownShown, shown.subList(0, ownShown.size()), "run " + run + ": the holder's own rows are not first, in order");
            assertEquals(heldShown, shown.subList(ownShown.size(), shown.size()), "run " + run + ": the held ship's rows are not after, in order");
            GridRows.Rows cut = GridRows.cut(shown, ownShown.size());
            assertEquals(ownShown, cut.rows(), "run " + run + ": a cap at the holder's rows cut one of them");
            assertEquals(heldShown.size(), cut.cut(), "run " + run + ": the cap did not cut every held ship's row");
        }
    }

    @Test
    void theCapIs256Rows() {
        List<GridRows.Row> seen = new ArrayList<>();
        for (int at = 0; at < 300; at++) {
            seen.add(new GridRows.Row(new BlockPos(at, 0, 0), BLOCKS.get(1)));
        }
        GridRows.Rows rows = GridRows.of(seen, row -> false, GridRows.CAP);
        assertEquals(256, rows.rows().size());
        assertEquals(44, rows.cut());
    }
}
