package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The wait-spot check ({@link WaitSpots}): a spot a test waits on to load keeps four chunks from every other test's spot in its batch. */
class WaitSpotsTest {
    private static final String SPACE = "void_reclaimer:deep_space";
    private static final WaitSpots.Spot HELD = new WaitSpots.Spot("aDeck", "entity-ticking area", SPACE, 1_000, 2_000, false);

    @Test
    void aSpotWaitedOnWithinFourChunksOfAnotherTestsClashesAndNamesBoth() {
        // The 2026-11-30 clash: another test's area 46 blocks off had the circle deck's landing loaded, so it never waited.
        WaitSpots.Spot landing = new WaitSpots.Spot("aCircle", "planned landing", SPACE, 1_046, 2_000, true);
        assertEquals(Optional.of("a wait-spot clash in one batch: aCircle's planned landing (1046, 2000) is within 64 blocks of aDeck's"
                        + " entity-ticking area (1000, 2000) along x and z, so planned landing may be loaded before aCircle waits on it;"
                        + " give one of the tests a spot of its own"),
                WaitSpots.clash(List.of(HELD), landing));
        assertTrue(WaitSpots.clash(List.of(landing), new WaitSpots.Spot("aDeck", "loaded area", SPACE, 1_000, 1_936, false)).isPresent(),
                "the spot waited on written first is checked against the later one too");
        assertEquals(Optional.empty(), WaitSpots.clash(List.of(landing), new WaitSpots.Spot("aDeck", "loaded area", SPACE, 1_000, 1_935, false)));
        assertEquals(Optional.empty(), WaitSpots.clash(List.of(HELD), new WaitSpots.Spot("aCircle", "far shell", SPACE, 1_065, 2_000, true)));
    }

    @Test
    void heldSpotsOwnSpotsAndOtherLevelsNeverClash() {
        assertEquals(Optional.empty(), WaitSpots.clash(List.of(HELD), new WaitSpots.Spot("aPlayer", "loaded area", SPACE, 1_010, 2_000, false)),
                "two held areas are GameTestSpotsTest's to keep apart");
        assertEquals(Optional.empty(), WaitSpots.clash(List.of(HELD), new WaitSpots.Spot("aDeck", "far shell", SPACE, 1_010, 2_000, true)),
                "a test's own area and the spot it waits on may lie together");
        assertEquals(Optional.empty(), WaitSpots.clash(List.of(HELD),
                new WaitSpots.Spot("aPlayer", "far shell", "void_reclaimer:ruined_earth", 1_010, 2_000, true)), "another level is another place");
    }

    @Test
    void aBookForgetsItsSpotsWhenABatchStarts() {
        WaitSpots.Book book = new WaitSpots.Book();
        assertEquals(Optional.empty(), book.mark(HELD));
        assertTrue(book.mark(new WaitSpots.Spot("aShell", "far shell", SPACE, 1_020, 2_000, true)).isPresent());
        book.clear();
        assertEquals(0, book.size());
        assertEquals(Optional.empty(), book.mark(new WaitSpots.Spot("aShell", "far shell", SPACE, 1_020, 2_000, true)));
    }
}
