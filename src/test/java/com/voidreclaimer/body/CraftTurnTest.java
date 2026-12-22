package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The mouse turning a big body itself ({@link CraftTurn}): the view gets the body's rate and no more, and none of it is saved up. */
class CraftTurnTest {
    /** A tick's worth of time allows a tick's worth of turn, half a tick half of it. */
    @Test
    void theViewGetsTheBodysRateForTheTimeThatPassed() {
        assertEquals(0.75, CraftTurn.allowed(0.75, CraftTurn.NANOS_PER_TICK), 1e-9);
        assertEquals(0.375, CraftTurn.allowed(0.75, CraftTurn.NANOS_PER_TICK / 2), 1e-9);
    }

    /** A mouse that rested a second gets two ticks of turn, not twenty: it can't whip a big body round after a pause. */
    @Test
    void aRestedMouseSavesNothingUp() {
        assertEquals(1.5, CraftTurn.allowed(0.75, 20 * CraftTurn.NANOS_PER_TICK), 1e-9);
        assertEquals(0.0, CraftTurn.allowed(0.75, -5L), 1e-9);
    }

    /** A small move goes through whole; a sweep is cut to what is allowed, along its own direction. */
    @Test
    void aSweepIsCutToWhatTheBodyCanTurn() {
        assertEquals(1.0, CraftTurn.scale(0.3, 0.4, 0.75), 1e-9);
        double scale = CraftTurn.scale(30.0, 40.0, 0.75);
        assertEquals(0.75, Math.hypot(30.0 * scale, 40.0 * scale), 1e-9);
        assertEquals(0.0, CraftTurn.scale(30.0, 40.0, 0.0), 1e-9);
        assertEquals(1.0, CraftTurn.scale(0.0, 0.0, 0.0), 1e-9);
    }

    /** A body held back by a wall stops its view too, three ticks of turn ahead; turning back toward the body is always free. */
    @Test
    void theViewDoesNotLeaveAHeldBodyBehind() {
        assertFalse(CraftTurn.tooFarAhead(1.0, 2.0, 0.75));
        assertTrue(CraftTurn.tooFarAhead(2.0, 2.5, 0.75));
        assertFalse(CraftTurn.tooFarAhead(10.0, 9.0, 0.75));
    }
    /** L19, the owner's answer of 2026-11-28: the roll keys and the mouse share the body's rate, so together they never outrun it. */
    @Test
    void theRollAndTheMouseShareTheBodysRate() {
        assertEquals(0.75, CraftTurn.mouseRate(0.75, 0.0), 1e-9);
        assertEquals(0.0, CraftTurn.mouseRate(0.75, 0.75), 1e-9);
        assertEquals(0.0, CraftTurn.mouseRate(0.75, 1.0), 1e-9);
        assertEquals(Math.sqrt(0.75), CraftTurn.mouseRate(1.0, 0.5), 1e-9);
        double mouse = CraftTurn.mouseRate(0.75, 0.3);
        assertEquals(0.75, Math.hypot(mouse, 0.3), 1e-9);
        assertEquals(Double.POSITIVE_INFINITY, CraftTurn.mouseRate(Double.POSITIVE_INFINITY, 0.5));
    }
}
