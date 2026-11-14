package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.space.OrbitMath;
import org.junit.jupiter.api.Test;

/** A flying body's black hole row (black holes Phase 2): where its own point of no return is, and which row shows where. */
class BlackHoleHudLineTest {
    private static final double EDGE = 24;
    private static final double GM = OrbitMath.strength(EDGE);
    private static final double REACH = OrbitMath.REACH * EDGE;

    @Test
    void theRowTurnsRedAtTheBodysOwnPointOfNoReturn() {
        double drone = BlackHoleHudLine.noReturn(GM, OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertEquals(3 * EDGE, drone, 1e-9);
        double stronger = BlackHoleHudLine.noReturn(GM, 2 * OrbitMath.ESCAPE_THRUST, EDGE, REACH);
        assertEquals(2.121 * EDGE, stronger, 0.01 * EDGE);
        assertEquals(1, BlackHoleHudLine.state(drone + 0.1, EDGE, REACH, drone), "outside its point a body can still get away");
        assertEquals(2, BlackHoleHudLine.state(drone, EDGE, REACH, drone));
        assertEquals(1, BlackHoleHudLine.state(drone - 1, EDGE, REACH, stronger), "a stronger body is still free at a Drone's point");
        assertEquals(2, BlackHoleHudLine.state(stronger - 1, EDGE, REACH, stronger));
    }

    @Test
    void thePointIsNeverInsideTheEdgeNorPastTheReach() {
        assertEquals(EDGE, BlackHoleHudLine.noReturn(GM, 1e6, EDGE, REACH), 1e-9, "a body strong enough to get out anywhere is still taken at the edge");
        assertEquals(REACH, BlackHoleHudLine.noReturn(GM, 0, EDGE, REACH), 1e-9, "with no thrust it is past the point anywhere the pull is felt");
        assertEquals(2, BlackHoleHudLine.state(REACH, EDGE, REACH, REACH));
    }

    @Test
    void nothingShowsOutOfTheReachOrWithNoBlackHoleNear() {
        assertEquals(0, BlackHoleHudLine.state(REACH + 0.1, EDGE, REACH, 3 * EDGE));
        assertEquals(0, BlackHoleHudLine.state(10, 0, REACH, 3 * EDGE), "none near has an edge of 0, whatever else it says");
    }
}
