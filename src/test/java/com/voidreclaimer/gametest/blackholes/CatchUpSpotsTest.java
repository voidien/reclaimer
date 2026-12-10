package com.voidreclaimer.gametest.blackholes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The catch-up tests' spot check ({@link CatchUpSpots}): a spot too near another test's of its batch fails, naming both. Its waiting half
 * is the harness's {@code WaitSpots} now ({@code WaitSpotsTest}).
 */
class CatchUpSpotsTest {
    private static final CatchUpSpots.Mark START = new CatchUpSpots.Mark("aDeck", "start", 1_000, 80, 2_000);

    private static CatchUpSpots.Mark mark(String test, String what, double x, double y, double z) {
        return new CatchUpSpots.Mark(test, what, x, y, z);
    }

    @Test
    void twoSpotsWithinTwoChunksClashAndNameBoth() {
        // 32 along each axis is still within; 33 along any one is clear.
        assertEquals(Optional.of("aPlayer's planned landing (1032, 112, 1968) is within 32 blocks of aDeck's start (1000, 80, 2000):"
                        + " their decks can meet; give one of the tests a spot of its own"),
                CatchUpSpots.clash(List.of(START), mark("aPlayer", "planned landing", 1_032, 112, 1_968)));
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(START), mark("aPlayer", "start", 1_033, 80, 2_000)));
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(START), mark("aPlayer", "start", 1_000, 80, 1_967)));
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(START), mark("aPlayer", "start", 1_000, 113, 2_000)),
                "a deck high above another meets nothing");
    }

    @Test
    void aTestsOwnSpotsAndAnotherBatchsNeverClash() {
        CatchUpSpots spots = new CatchUpSpots();
        assertEquals(Optional.empty(), spots.mark("on", START));
        assertEquals(Optional.empty(), spots.mark("on", mark("aDeck", "planned landing", 1_010, 80, 2_000)),
                "a test's start and landing may lie together");
        assertEquals(Optional.empty(), spots.mark("capped", mark("aCap", "start", 1_000, 80, 2_000)),
                "batches of different names never run together");
        Optional<String> clash = spots.mark("on", mark("aPlayer", "start", 1_020, 80, 2_010));
        assertTrue(clash.isPresent() && clash.get().contains("aPlayer's start") && clash.get().contains("aDeck's start"),
                "the second test of a batch to write a spot near the first's fails, naming both: " + clash);
        spots.clear();
        assertEquals(Optional.empty(), spots.mark("on", mark("aPlayer", "start", 1_020, 80, 2_010)), "a batch's end forgets it");
    }
}
