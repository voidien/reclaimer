package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SeatBackTest {
    /** A plot is given to the next vessel once its own is gone: in deep space only a named vessel, or one still where the player left it, is theirs. */
    @Test
    void aVesselSinceGivenThePlotIsNotTheirs() {
        assertTrue(SeatBack.theirs(true, true, 5_000), "the ledger names it, wherever it flew");
        assertTrue(SeatBack.theirs(false, true, 10), "no line after a crash, and it is where they left it");
        assertFalse(SeatBack.theirs(false, true, 5_000), "no line, and a vessel far off has the plot");
        assertTrue(SeatBack.theirs(false, false, 5_000), "no line is written outside deep space");
    }
}
