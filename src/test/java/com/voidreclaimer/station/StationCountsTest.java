package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class StationCountsTest {
    @Test
    void twoReadersOfOneStationAtDifferentTimesSeeTheSameCountWhileItIsKept() {
        StationCounts<String> counts = new StationCounts<>(200);
        AtomicInteger size = new AtomicInteger(50);
        assertEquals(50, counts.get("deck", 1_000, k -> size.get()));
        size.set(60);
        // A second heart reads seven seconds later: it sees the count the first took, not its own fresh one.
        assertEquals(50, counts.get("deck", 1_140, k -> size.get()));
        assertEquals(50, counts.get("deck", 1_199, k -> size.get()));
    }

    @Test
    void theCountIsTakenAgainOnceItIsOldEnoughAndTheNextReaderSeesIt() {
        StationCounts<String> counts = new StationCounts<>(200);
        AtomicInteger size = new AtomicInteger(50);
        counts.get("deck", 1_000, k -> size.get());
        size.set(60);
        assertEquals(60, counts.get("deck", 1_200, k -> size.get()));
        size.set(70);
        assertEquals(60, counts.get("deck", 1_300, k -> size.get()));
    }

    @Test
    void eachStationHasItsOwnCount() {
        StationCounts<String> counts = new StationCounts<>(200);
        assertEquals(50, counts.get("deck", 10, k -> 50));
        assertEquals(7, counts.get("pier", 10, k -> 7));
        assertEquals(50, counts.get("deck", 11, k -> 99));
    }

    @Test
    void aClockThatWentBackCountsAgain() {
        StationCounts<String> counts = new StationCounts<>(200);
        counts.get("deck", 5_000, k -> 50);
        assertEquals(30, counts.get("deck", 40, k -> 30));
    }

    @Test
    void theCountIsAskedOncePerKeeping() {
        StationCounts<String> counts = new StationCounts<>(200);
        AtomicInteger asked = new AtomicInteger();
        for (int tick = 0; tick < 199; tick++) {
            counts.get("deck", tick, k -> asked.incrementAndGet());
        }
        assertEquals(1, asked.get());
    }
}
