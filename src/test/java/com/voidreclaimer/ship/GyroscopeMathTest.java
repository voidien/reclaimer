package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GyroscopeMathTest {
    @Test
    void aHeavierShipTurnsSlowerAndNeverBelowNothing() {
        assertEquals(1.0, GyroscopeMath.turn(0.0, 1.0, 1000.0), 1e-9);
        assertEquals(0.5, GyroscopeMath.turn(1000.0, 1.0, 1000.0), 1e-9);
        assertEquals(1.0 / 6.0, GyroscopeMath.turn(5000.0, 1.0, 1000.0), 1e-9);
    }

    @Test
    void itMaySpinUpOnlyWithEnoughLeftToStop() {
        // 2 rad/s at 1 rad/s^2 takes 40 ticks to stop: 800 FE at 20 FE/t, with a quarter to spare.
        assertTrue(GyroscopeMath.maySpinUp(2.0, 1.0, 1000, 20));
        assertFalse(GyroscopeMath.maySpinUp(2.0, 1.0, 999, 20));
        assertTrue(GyroscopeMath.maySpinUp(0.0, 1.0, 0, 20), "a still ship needs nothing to stop");
        assertFalse(GyroscopeMath.maySpinUp(0.0, 0.0, 1000, 20), "no gyroscope can do it");
    }
}
