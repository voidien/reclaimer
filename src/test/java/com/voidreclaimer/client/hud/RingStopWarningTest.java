package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When the HUD warns that a slowing ring will let the body go ({@link RingStopWarning}). */
class RingStopWarningTest {
    /** The default release: 0.8 of a quarter of normal gravity, in blocks per tick squared. */
    private static final double RELEASE = 0.8 * 0.25 * 0.08;

    @Test
    void aFallingPullNearReleaseWarns() {
        assertTrue(RingStopWarning.shows(true, RELEASE * 1.5, RELEASE * 1.7, RELEASE));
        assertTrue(RingStopWarning.shows(true, RELEASE * RingStopWarning.NEAR, RELEASE * 3.0, RELEASE));
    }

    @Test
    void aSteadyOrRisingPullDoesNot() {
        assertFalse(RingStopWarning.shows(true, RELEASE * 1.2, RELEASE * 1.2, RELEASE));
        assertFalse(RingStopWarning.shows(true, RELEASE * 1.2, RELEASE * 1.0, RELEASE));
    }

    @Test
    void aFallingPullFarAboveReleaseDoesNot() {
        assertFalse(RingStopWarning.shows(true, RELEASE * RingStopWarning.NEAR * 1.01, RELEASE * 4.0, RELEASE));
    }

    @Test
    void onlyABodyTheSpinHoldsIsWarned() {
        assertFalse(RingStopWarning.shows(false, RELEASE * 1.2, RELEASE * 1.7, RELEASE));
        assertFalse(RingStopWarning.shows(true, 0.0, RELEASE, 0.0));
    }

    @Test
    void theTrendIsReadOverItsWholeSpan() {
        RingStopWarning warning = new RingStopWarning();
        // Steady near release: nothing, however long.
        for (int i = 0; i < 3 * RingStopWarning.TREND_TICKS; i++) {
            assertFalse(warning.tick(true, RELEASE * 1.5, RELEASE), "a steady pull warned at tick " + i);
        }
        // One step down, as the server tells a slowly falling pull: it warns for the span the step is in its memory, then no more.
        int warned = 0;
        for (int i = 0; i < 3 * RingStopWarning.TREND_TICKS; i++) {
            if (warning.tick(true, RELEASE * 1.4, RELEASE)) {
                warned++;
            }
        }
        assertTrue(warned == RingStopWarning.TREND_TICKS, "a step down warned for " + warned + " ticks");
    }

    @Test
    void lettingGoForgetsTheTrend() {
        RingStopWarning warning = new RingStopWarning();
        warning.tick(true, RELEASE * 1.8, RELEASE);
        assertFalse(warning.tick(false, 0.0, RELEASE));
        // Taken again lower: the pull before the let-go is not a trend.
        assertFalse(warning.tick(true, RELEASE * 1.2, RELEASE));
    }
}
