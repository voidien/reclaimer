package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** After a let-go, a packet within the carried speed's reach is spared vanilla's "too quick" check for a few ticks, and nothing else is. */
class ReleaseGraceTest {
    private static final ReleaseGrace.Mark AT_100_BPS = new ReleaseGrace.Mark(1_000L, 5.0);

    @Test
    void aGapWithinTheCarriedSpeedsReachIsSparedForTheGrace() {
        for (int after = 0; after <= ReleaseGrace.TICKS; after++) {
            assertTrue(ReleaseGrace.allows(AT_100_BPS, 1_000L + after, 15.0), "15 blocks at 100 b/s, " + after + " ticks after the let-go");
        }
        assertTrue(ReleaseGrace.allows(AT_100_BPS, 1_000L, 5.0 * ReleaseGrace.TICKS), "a gap right at the bound");
    }

    @Test
    void aLaterPacketABiggerGapOrNoLetGoIsCheckedAsBefore() {
        assertFalse(ReleaseGrace.allows(AT_100_BPS, 1_000L + ReleaseGrace.TICKS + 1, 15.0), "past the grace");
        assertFalse(ReleaseGrace.allows(AT_100_BPS, 1_000L, 5.0 * ReleaseGrace.TICKS + 0.01), "over the bound");
        assertFalse(ReleaseGrace.allows(AT_100_BPS, 999L, 15.0), "a packet before the let-go");
        assertFalse(ReleaseGrace.allows(new ReleaseGrace.Mark(1_000L, 0.0), 1_000L, 11.0), "a let-go at no speed");
        assertFalse(ReleaseGrace.allows(null, 1_000L, 0.0), "never let go");
        assertFalse(ReleaseGrace.allows(AT_100_BPS, 1_000L, Double.NaN), "a NaN gap");
    }
}
