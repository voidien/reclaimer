package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OutOfPowerTest {
    @Test
    void aHeldPushOnEmptyIsToldOnceAPress() {
        OutOfPower state = OutOfPower.IDLE;
        int told = 0;
        for (int tick = 0; tick < 60; tick++) {
            OutOfPower next = state.next(true, true);
            told += next.told() && !state.told() ? 1 : 0;
            state = next;
            assertEquals(tick + 1 >= OutOfPower.WAIT, state.told(), "tick " + tick);
        }
        assertEquals(1, told);
        assertFalse(state.next(false, true).told(), "let go, the next press is told again");
    }

    /** Batteries that empty while the key is held are told of then, and a tick or two on empty between supplies is not. */
    @Test
    void itIsToldWhenTheyRunDryAndNotForABlink() {
        OutOfPower state = OutOfPower.IDLE;
        for (int tick = 0; tick < 100; tick++) {
            state = state.next(true, tick % 5 == 0);
        }
        assertFalse(state.told());
        for (int tick = 0; tick < OutOfPower.WAIT; tick++) {
            state = state.next(true, true);
        }
        assertTrue(state.told());
    }

    @Test
    void aVesselIsDryOnlyWhenEveryKindItCarriesIs() {
        assertEquals("energy", OutOfPower.dry(10, 1_000, 0, 0));
        assertEquals("fuel", OutOfPower.dry(0, 0, 0, 8_000));
        assertEquals("both", OutOfPower.dry(0, 1_000, 0, 8_000));
        assertNull(OutOfPower.dry(0, 1_000, 4_000, 8_000), "its fuel thrusters still push");
        assertNull(OutOfPower.dry(100, 1_000, 0, 0));
        assertNull(OutOfPower.dry(0, 0, 0, 0), "it carries nothing to run out of");
    }
}
