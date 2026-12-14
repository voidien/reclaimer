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

    /** setTurn's axes are a Helm's facing the ship's north: nose up about east (+x), turn left about up (+y), roll right about north (-z). */
    @Test
    void aComputersTurnIsAboutTheHelmsAxesFacingNorth() {
        assertAxis(1, 0, 0, GyroscopeMath.shipTurn(1, 0, 0));
        assertAxis(0, 1, 0, GyroscopeMath.shipTurn(0, 1, 0));
        assertAxis(0, 0, -1, GyroscopeMath.shipTurn(0, 0, 1));
        assertAxis(-1, 0.5, 0, GyroscopeMath.shipTurn(-3, 0.5, 0));
    }

    private static void assertAxis(double x, double y, double z, org.joml.Vector3d actual) {
        assertEquals(x, actual.x, 1e-12, "x of " + actual);
        assertEquals(y, actual.y, 1e-12, "y of " + actual);
        assertEquals(z, actual.z, 1e-12, "z of " + actual);
    }
}
