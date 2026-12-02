package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The rest line of {@code debug held} ({@link HoldReadout#rest(int, String, String, long)}; the idea row n1201d-held-readout-rest). */
class HoldReadoutRestTest {
    @Test
    void aRestSaysItsAnswersAndWhenTheSafetySweepFalls() {
        assertEquals("  at rest: its sweep answered from its rest 37 times in a row, a safety sweep after 63 more (one in 100)",
                HoldReadout.rest(37, null, null, 0L));
        assertEquals("  at rest: its sweep answered from its rest 1 time in a row, a safety sweep after 99 more (one in 100)",
                HoldReadout.rest(1, null, null, 0L));
        assertEquals("  at rest: its sweep answered from its rest 100 times in a row, its next sweep is a safety sweep (one in 100)",
                HoldReadout.rest(RestSweep.RECHECK, null, null, 0L));
    }

    @Test
    void aRestJustBegunIsAnsweredNext() {
        assertEquals("  at rest: its last sweep, made anew, moved it nowhere, so the next is answered from it; a safety sweep after 100 answers",
                HoldReadout.rest(0, null, null, 0L));
    }

    @Test
    void noRestSaysWhyAndHowTheLastOneEnded() {
        assertEquals("  not at rest, swept anew each move: " + Holds.NO_REST_MOVED, HoldReadout.rest(-1, Holds.NO_REST_MOVED, null, 0L));
        assertEquals("  not at rest, swept anew each move: " + Holds.NO_REST_MOVED + "; its last rest ended 12 ticks ago: " + RestSweep.ENDED_SPEED,
                HoldReadout.rest(-1, Holds.NO_REST_MOVED, RestSweep.ENDED_SPEED, 12L));
        assertEquals("  at rest: its sweep answered from its rest 3 times in a row, a safety sweep after 97 more (one in 100); its last rest ended 1 tick ago: "
                + RestSweep.ENDED_SAFETY, HoldReadout.rest(3, null, RestSweep.ENDED_SAFETY, 1L));
    }
}
