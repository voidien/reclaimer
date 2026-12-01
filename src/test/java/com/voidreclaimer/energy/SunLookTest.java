package com.voidreclaimer.energy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SunLookTest {
    @Test
    void aLookHoldsForASecondAndThenGoesStale() {
        assertFalse(SunLook.due(1_000L, 1_000L), "a look made this tick is stale already");
        assertFalse(SunLook.due(1_000L, 1_000L + SunLook.LOOK_TICKS - 1), "a look went stale before its second was up");
        assertTrue(SunLook.due(1_000L, 1_000L + SunLook.LOOK_TICKS), "a look held past its second");
        assertTrue(SunLook.due(1_000L, 50_000L), "a look held long after its second");
    }

    @Test
    void aSecondIsTwentyTicksAsForTheDroneAndThePanel() {
        assertTrue(SunLook.LOOK_TICKS == 20, "the body looks every " + SunLook.LOOK_TICKS + " ticks");
    }

    @Test
    void aClockThatWentBackLooksAgain() {
        assertTrue(SunLook.due(1_000L, 999L), "a look from the future was trusted");
    }

    @Test
    void noLookYetMeansTheFirstTickLooks() {
        assertTrue(SunLook.NONE.due(0L, null), "a body with no look yet waited");
        assertTrue(SunLook.NONE.due(5L, null), "a body with no look yet waited");
    }
}
