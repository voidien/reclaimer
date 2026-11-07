package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The Helm's velocity turned back into the world for the prograde marker and the vertical speed. */
class ProgradeTest {
    private static final double EPS = 1.0E-9;

    @Test
    void anUnturnedShipGoesAlongItsHelmsAxes() {
        Quaterniond level = new Quaterniond();
        assertNear(new Vector3d(0, 0, -2), Prograde.world(level, Direction.NORTH, new double[] {2, 0, 0}), "forward from a chair facing north");
        assertNear(new Vector3d(3, 0, 0), Prograde.world(level, Direction.NORTH, new double[] {0, 3, 0}), "its right is east");
        assertNear(new Vector3d(0, 1, 0), Prograde.world(level, Direction.NORTH, new double[] {0, 0, 1}), "its up is up");
        assertNear(new Vector3d(2, 0, 0), Prograde.world(level, Direction.EAST, new double[] {2, 0, 0}), "forward from a chair facing east");
        assertNear(new Vector3d(-1, 0, -4), Prograde.world(level, Direction.NORTH, new double[] {4, -1, 0}), "forward and left at once");
    }

    @Test
    void aShipWithItsNoseUpClimbsAtItsForwardSpeed() {
        // Turned a quarter about east: its north end rises. (Not rotationX: in JOML 1.10.5 Quaterniond.rotationX sets z for w.)
        Quaterniond noseUp = new Quaterniond().rotationAxis(Math.toRadians(90), 1, 0, 0);
        Vector3d way = Prograde.world(noseUp, Direction.NORTH, new double[] {5, 0, 0});
        assertEquals(5, way.y, EPS, "climbing");
        assertEquals("+5.0", Prograde.vertical(way.y));
        assertEquals(-5, Prograde.world(noseUp, Direction.SOUTH, new double[] {5, 0, 0}).y, EPS, "the chair facing the low end sinks");
    }

    @Test
    void theMarkerShowsTheWayAheadOfTheCamera() {
        Vector3d north = new Vector3d(0, 0, -1);
        assertTrue(Prograde.ahead(north, new Vector3f(0, 0, -1)), "looking where the ship goes");
        assertFalse(Prograde.ahead(north, new Vector3f(0, 0, 1)), "looking back: the retrograde is ahead");
        assertTrue(Prograde.ahead(north, new Vector3f(1, 0, 0)), "side on counts as ahead");
        assertTrue(Prograde.ahead(north, new Vector3f(0.6f, 0, -0.8f)), "half ahead");
    }

    @Test
    void theVerticalSpeedReadsSignedToATenth() {
        assertEquals("+1.2", Prograde.vertical(1.234));
        assertEquals("-0.4", Prograde.vertical(-0.44));
        assertEquals("0.0", Prograde.vertical(0.04), "level, not +0.0");
        assertEquals("0.0", Prograde.vertical(-0.04), "level, not -0.0");
        assertEquals("-12.5", Prograde.vertical(-12.46));
    }

    private static void assertNear(Vector3d expected, Vector3d actual, String what) {
        assertTrue(expected.distance(actual) < EPS, what + ": expected " + expected + " but was " + actual);
    }
}
