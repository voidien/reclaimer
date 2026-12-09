package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class GraveyardTest {
    private static final int SEEDS = 30;

    private static long count(List<RelicShape.Cell> cells, String part) {
        return cells.stream().filter(cell -> cell.part().equals(part)).count();
    }

    @Test
    void theSameRandomBuildsTheSameGraveyard() {
        assertEquals(new Graveyard().build(RandomSource.create(9L), 60), new Graveyard().build(RandomSource.create(9L), 60));
    }

    @Test
    void onlyTheFlagshipKeepsItsCoreAndEveryHullItsLockers() {
        for (long seed = 0; seed < SEEDS; seed++) {
            List<RelicShape.Cell> cells = new Graveyard().build(RandomSource.create(seed), 60);
            assertEquals(1L, count(cells, RelicShape.CORE), "cores at seed " + seed);
            assertTrue(count(cells, RelicShape.LOCKER) >= Graveyard.FEWEST + 1, "lockers at seed " + seed + ": " + count(cells, RelicShape.LOCKER));
        }
    }

    @Test
    void theHullsSpreadRoundTheFlagship() {
        for (int length : new int[] {20, 50, 80}) {
            int spread = Math.max(Graveyard.LEAST_SPREAD, length);
            for (long seed = 0; seed < SEEDS; seed++) {
                List<RelicShape.Cell> cells = new Graveyard().build(RandomSource.create(seed), length);
                int reach = cells.stream().mapToInt(cell -> Math.max(Math.abs(cell.at().getX()), Math.abs(cell.at().getZ()))).max().orElse(0);
                int rise = cells.stream().mapToInt(cell -> Math.abs(cell.at().getY())).max().orElse(0);
                assertTrue(reach > Graveyard.LONGEST_HULL / 2 + 3, "no hull beyond the flagship at seed " + seed + ", length " + length);
                assertTrue(reach <= spread + Graveyard.LONGEST_HULL / 2 + 3, "reaches " + reach + " at seed " + seed + ", length " + length);
                assertTrue(rise <= Graveyard.RISE + 12, "rises " + rise + " at seed " + seed);
            }
        }
    }

    @Test
    void aboutOneFarRegionInFortyHoldsAGraveyard() {
        int seeds = 40_000;
        int far = 0;
        for (long seed = 0; seed < seeds; seed++) {
            long mixed = seed * 0x9E3779B97F4A7C15L;
            assertFalse(Graveyards.holds(mixed, 19_999.0, 0.025, 20_000.0), "a graveyard nearer than its distance");
            assertFalse(Graveyards.holds(mixed, 50_000.0, 0.0, 20_000.0), "a graveyard at share 0");
            assertTrue(Graveyards.holds(mixed, 20_000.0, 1.0, 20_000.0), "no graveyard at share 1");
            far += Graveyards.holds(mixed, 30_000.0, 0.025, 20_000.0) ? 1 : 0;
        }
        assertTrue(far > seeds / 40 * 0.8 && far < seeds / 40 * 1.2, far + " graveyards in " + seeds + " far regions");
    }
}
