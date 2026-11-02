package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RelicPickTest {
    private record Option(String name, int weight) {}

    private static final int SPOTS = 40_000;
    private static final List<Option> DESIGNS = List.of(new Option("skiff", 10), new Option("probe", 10), new Option("ark", 4), new Option("great", 2));

    private static Option pick(long seed, List<Option> options) {
        return RelicPick.pick(seed * 7_919L, options, option -> option.name().hashCode(), Option::weight);
    }

    @Test
    void nothingToPickFromPicksNothing() {
        assertNull(pick(1L, List.of()));
    }

    @Test
    void theSameSpotPicksTheSame() {
        assertEquals(pick(5L, DESIGNS), pick(5L, DESIGNS));
    }

    @Test
    void weightSharesTheSpots() {
        int skiffs = 0;
        int greats = 0;
        for (long seed = 0; seed < SPOTS; seed++) {
            Option picked = pick(seed, DESIGNS);
            skiffs += picked.name().equals("skiff") ? 1 : 0;
            greats += picked.name().equals("great") ? 1 : 0;
        }
        double perUnit = SPOTS / 26.0;
        assertTrue(Math.abs(skiffs - 10 * perUnit) < 0.1 * 10 * perUnit, skiffs + " skiffs");
        assertTrue(Math.abs(greats - 2 * perUnit) < 0.15 * 2 * perUnit, greats + " greats");
    }

    @Test
    void aNewDesignTakesOnlyItsShare() {
        List<Option> more = new ArrayList<>(DESIGNS);
        more.add(new Option("from_a_pack", 3));
        int moved = 0;
        for (long seed = 0; seed < SPOTS; seed++) {
            Option before = pick(seed, DESIGNS);
            Option after = pick(seed, more);
            if (!before.equals(after)) {
                moved++;
                assertEquals("from_a_pack", after.name(), "a spot moved to another old design");
            }
        }
        double share = 3.0 / 29.0;
        assertTrue(Math.abs(moved / (double) SPOTS - share) < 0.02, moved + " of " + SPOTS + " moved");
    }

    @Test
    void theOrderOfTheListChangesNothing() {
        List<Option> reversed = new ArrayList<>(DESIGNS);
        java.util.Collections.reverse(reversed);
        for (long seed = 0; seed < 1_000; seed++) {
            assertEquals(pick(seed, DESIGNS), pick(seed, reversed));
        }
    }
}
