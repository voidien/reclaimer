package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GForceShownTest {
    @Test
    void nothingShowsUnderFiveG() {
        GForceShown shown = new GForceShown();
        shown.tick(4.9, 4.9);
        assertFalse(shown.shows(), "4.9 g read and held shows nothing");
        shown.tick(GForceShown.SHOW_FROM, 0.0);
        assertTrue(shown.shows(), "a reading of 5 g shows");
    }

    @Test
    void aHeldLoadShowsTheMeterAfterTheReadingFalls() {
        GForceShown shown = new GForceShown();
        for (int tick = 0; tick <= GForceShown.HOLD_TICKS; tick++) {
            shown.tick(1.0, 6.0);
        }
        assertTrue(shown.shows(), "a load of 6 g shows with a reading of 1 g");
        assertEquals(1.0, shown.reading(), 1e-9);
        assertEquals(6.0, shown.load(), 1e-9);
    }

    @Test
    void aSpikeStaysUpForTwoSecondsThenFalls() {
        GForceShown shown = new GForceShown();
        shown.tick(62.5, 0.4);
        for (int tick = 1; tick <= GForceShown.HOLD_TICKS; tick++) {
            shown.tick(0.0, 0.4);
            assertEquals(62.5, shown.reading(), 1e-9, "a crash's spike still shows " + tick + " ticks on");
            assertTrue(shown.shows());
        }
        shown.tick(0.0, 0.4);
        assertEquals(0.0, shown.reading(), 1e-9, "the spike is gone after " + GForceShown.HOLD_TICKS + " ticks");
        assertFalse(shown.shows());
    }

    @Test
    void aHigherReadingTakesOverAndHoldsAfresh() {
        GForceShown shown = new GForceShown();
        shown.tick(8.0, 0.0);
        for (int tick = 0; tick < 30; tick++) {
            shown.tick(2.0, 0.0);
        }
        shown.tick(9.0, 0.0);
        for (int tick = 0; tick < 30; tick++) {
            shown.tick(2.0, 0.0);
        }
        assertEquals(9.0, shown.reading(), 1e-9, "the newer, higher reading is held its own two seconds");
    }

    @Test
    void notANumberShowsNothing() {
        GForceShown shown = new GForceShown();
        shown.tick(Double.NaN, Double.POSITIVE_INFINITY);
        assertFalse(shown.shows());
        shown.tick(-7.0, -7.0);
        assertFalse(shown.shows());
        assertEquals(0.0, shown.reading(), 1e-9);
    }

    @Test
    void aResetForgetsWhatWasHeld() {
        GForceShown shown = new GForceShown();
        shown.tick(30.0, 12.0);
        shown.reset();
        assertFalse(shown.shows());
        assertEquals(0.0, shown.load(), 1e-9);
    }

    @Test
    void theBarFillsToTheHeldLimit() {
        assertEquals(0.5, GForceShown.fill(5.0, 10.0), 1e-9);
        assertEquals(1.0, GForceShown.fill(14.0, 10.0), 1e-9, "past the limit the bar is full, never over");
        assertEquals(0.0, GForceShown.fill(5.0, 0.0), 1e-9, "no limit known, no fill");
        assertEquals(0.0, GForceShown.fill(Double.NaN, 10.0), 1e-9);
        assertEquals(0.0, GForceShown.fill(5.0, Double.POSITIVE_INFINITY), 1e-9);
    }
}
