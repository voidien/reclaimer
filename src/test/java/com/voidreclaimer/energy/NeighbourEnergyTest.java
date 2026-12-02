package com.voidreclaimer.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** When a block's cached neighbour energy handles are built afresh: never later than the refresh, and not all on one tick. */
class NeighbourEnergyTest {
    @Test
    void theNextRefreshIsAlwaysWithinOneInterval() {
        for (long now : new long[] {0L, 1L, 99L, 100L, 12_345L, 1_000_000_007L}) {
            for (long seed = -250; seed <= 250; seed += 7) {
                long next = NeighbourEnergy.nextRefresh(now, seed);
                assertTrue(next > now, "a refresh at " + next + " is not after " + now);
                assertTrue(next - now <= NeighbourEnergy.REFRESH_TICKS,
                        "a refresh " + (next - now) + " ticks off is later than " + NeighbourEnergy.REFRESH_TICKS);
                assertEquals(0, Math.floorMod(next + seed, NeighbourEnergy.REFRESH_TICKS), "a refresh off its own tick");
            }
        }
    }

    @Test
    void neighboursRefreshOnDifferentTicks() {
        Set<Long> ticks = new HashSet<>();
        for (int x = 0; x < 10; x++) {
            ticks.add(NeighbourEnergy.nextRefresh(5_000L, x + 80 + 8));
        }
        assertEquals(10, ticks.size(), "ten panels in a row refresh on " + ticks.size() + " ticks: " + ticks);
    }

    @Test
    void cachesAreStaleOnTheirDueTickAndWhenTheClockWentBack() {
        assertFalse(NeighbourEnergy.due(1_000L, 1_050L, 1_000L), "caches built this tick are stale already");
        assertFalse(NeighbourEnergy.due(1_000L, 1_050L, 1_049L), "caches went stale before they were due");
        assertTrue(NeighbourEnergy.due(1_000L, 1_050L, 1_050L), "caches outlived their due tick");
        assertTrue(NeighbourEnergy.due(1_000L, 1_050L, 90_000L), "caches outlived their due tick by far");
        assertTrue(NeighbourEnergy.due(1_000L, 1_050L, 999L), "caches built in the future were trusted");
    }

    @Test
    void aStaleAnswerLastsAtMostFiveSeconds() {
        assertEquals(100, NeighbourEnergy.REFRESH_TICKS, "the refresh is the note's five seconds");
    }
}
