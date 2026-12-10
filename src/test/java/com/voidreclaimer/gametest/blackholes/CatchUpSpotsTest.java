package com.voidreclaimer.gametest.blackholes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The catch-up tests' spot check ({@link CatchUpSpots}): a spot too near another test's of its batch fails, naming both. */
class CatchUpSpotsTest {
    private static final CatchUpSpots.Mark START = new CatchUpSpots.Mark("aDeck", "start", 1_000, 80, 2_000, false);

    private static CatchUpSpots.Mark mark(String test, String what, double x, double y, double z, boolean waits) {
        return new CatchUpSpots.Mark(test, what, x, y, z, waits);
    }

    @Test
    void twoSpotsWithinTwoChunksClashAndNameBoth() {
        // 32 along each axis is still within; 33 along any one is clear.
        assertEquals(Optional.of("aPlayer's planned landing (1032, 112, 1968) is within 32 blocks of aDeck's start (1000, 80, 2000):"
                        + " their decks can meet; give one of the tests a spot of its own"),
                CatchUpSpots.clash(List.of(START), mark("aPlayer", "planned landing", 1_032, 112, 1_968, false)));
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(START), mark("aPlayer", "start", 1_033, 80, 2_000, false)));
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(START), mark("aPlayer", "start", 1_000, 80, 1_967, false)));
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(START), mark("aPlayer", "start", 1_000, 113, 2_000, false)),
                "a deck high above another meets nothing");
    }

    @Test
    void aLandingThatMustWaitKeepsFourChunksFromEveryOtherSpotAtAnyHeight() {
        // The 2026-11-30 clash: another test's spot 46 blocks off had the circle deck's landing loaded, so it never waited.
        CatchUpSpots.Mark landing = mark("aCircle", "planned landing", 1_046, 300, 2_000, true);
        assertEquals(Optional.of("aCircle's planned landing (1046, 300, 2000) is within 64 blocks of aDeck's start (1000, 80, 2000) along x"
                        + " and z: the chunks of one can ready aCircle's landing before it waits; give one of the tests a spot of its own"),
                CatchUpSpots.clash(List.of(START), landing));
        assertTrue(CatchUpSpots.clash(List.of(landing), mark("aDeck", "start", 1_000, 80, 1_937, false)).isPresent(),
                "the waiting landing written first is checked against the later spot too");
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(landing), mark("aDeck", "start", 1_000, 80, 1_935, false)));
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(START), mark("aCircle", "planned landing", 1_065, 80, 2_000, true)));
        assertEquals(Optional.empty(), CatchUpSpots.clash(List.of(START), mark("aCircle", "planned landing", 1_046, 300, 2_000, false)),
                "a landing nobody waits for may lie that near");
    }

    @Test
    void aTestsOwnSpotsAndAnotherBatchsNeverClash() {
        CatchUpSpots spots = new CatchUpSpots();
        assertEquals(Optional.empty(), spots.mark("on", START));
        assertEquals(Optional.empty(), spots.mark("on", mark("aDeck", "planned landing", 1_010, 80, 2_000, true)),
                "a test's start and landing may lie together");
        assertEquals(Optional.empty(), spots.mark("capped", mark("aCap", "start", 1_000, 80, 2_000, false)),
                "batches of different names never run together");
        Optional<String> clash = spots.mark("on", mark("aPlayer", "start", 1_050, 80, 2_010, false));
        assertTrue(clash.isPresent() && clash.get().contains("aPlayer's start") && clash.get().contains("aDeck's planned landing"),
                "the second test of a batch to write a spot near the first's fails, naming both: " + clash);
        spots.clear();
        assertEquals(Optional.empty(), spots.mark("on", mark("aPlayer", "start", 1_050, 80, 2_010, false)), "a batch's end forgets it");
    }
}
