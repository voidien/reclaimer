package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A hold the server starts within a tick or two of moving the body itself is its placing, and its client then takes the word's feet. */
class ServerPlacedTest {
    @Test
    void aHoldInTheTickOfTheMoveOrTheNextTwoIsTheServers() {
        for (int after = 0; after <= ServerPlaced.TICKS; after++) {
            assertTrue(ServerPlaced.within(1_000L, 1_000L + after), "a hold " + after + " ticks after the server moved the body");
        }
        assertTrue(ServerPlaced.TICKS >= 1, "the rule's hold of a body woken on a level deck comes a tick after the wake's teleport");
    }

    @Test
    void aHoldLaterOrWithNoMoveIsNot() {
        assertFalse(ServerPlaced.within(1_000L, 1_000L + ServerPlaced.TICKS + 1), "a hold past the window");
        assertFalse(ServerPlaced.within(1_000L, 999L), "a move noted after the hold");
        assertFalse(ServerPlaced.within(ServerPlaced.NEVER, 0L), "never moved, at the world's first tick");
        assertFalse(ServerPlaced.within(ServerPlaced.NEVER, Long.MIN_VALUE + 1), "never moved: no overflow into the window");
    }

    @Test
    void aClientKeepsItsOwnPlaceOnlyWhenTheServerPlacedNothing() {
        assertTrue(ServerPlaced.ownPlace(false, false), "a body that landed by its own flight is where it sees itself");
        assertFalse(ServerPlaced.ownPlace(true, false), "a word the server marked as its placing, a flight tick after its teleport (a wake)");
        assertFalse(ServerPlaced.ownPlace(true, true), "a marked word heard with its teleport");
        assertFalse(ServerPlaced.ownPlace(false, true), "a scene's teleport heard with its word");
    }
}
