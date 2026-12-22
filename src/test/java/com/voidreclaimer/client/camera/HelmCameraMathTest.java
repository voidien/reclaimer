package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HelmCameraMathTest {
    /** The owner's report of 2026-12-13: at a Helm the camera stood a small body's 4 blocks back, inside the hull. */
    @Test
    void aPilotsCameraStandsOutsideTheWholeShip() {
        // A 12 x 6 x 8 ship, its pilot 3 blocks from the middle, in a small body's 4 blocks.
        double radius = HelmCameraMath.radius(12, 6, 8);
        assertEquals(0.5 * Math.sqrt(244), radius, 1e-9, "half the box's diagonal");
        float blocks = HelmCameraMath.distance(4f, radius, 3.0);
        assertEquals(HelmCameraMath.SHIP_FIT * radius + 3.0, blocks, 1e-4);
        assertTrue(blocks - 3.0 > radius, "behind the pilot by more than the pilot's offset plus the radius: outside the bounding sphere");
        // The whole ship inside the view: its angular radius seen from the camera stays within about 30 degrees.
        double seen = Math.toDegrees(Math.asin(radius / (blocks - 3.0)));
        assertTrue(seen <= 30.0 + 1e-3, "the ship fills at most a 60 degree cone, it was " + seen);
    }

    @Test
    void aBodyBiggerThanTheShipKeepsItsOwnDistance() {
        assertEquals(120f, HelmCameraMath.distance(120f, 5.0, 2.0), 1e-4, "a leviathan's own distance is further than a small ship's");
        assertEquals(4f, HelmCameraMath.distance(4f, 0.0, 2.0), 1e-4, "no ship size: the body's distance");
        assertEquals(4f, HelmCameraMath.distance(4f, Double.NaN, 2.0), 1e-4, "an unknown ship size: the body's distance");
    }

    /** The orbit zoom multiplies the ship's distance, so its widest zoom is several whole ships out, not a small body's 24 blocks. */
    @Test
    void theOrbitZoomsOutFromTheWholeShip() {
        float blocks = HelmCameraMath.distance(4f, 10.0, 4.0);
        assertEquals(blocks * OrbitState.MAX_ZOOM, HelmCameraMath.eventDistance(blocks, 1f, OrbitState.MAX_ZOOM), 1e-3);
        assertTrue(HelmCameraMath.eventDistance(blocks, 1f, OrbitState.MAX_ZOOM) >= 100f, "fully zoomed out, 100 blocks or more from a 20-block ship");
        // Vanilla multiplies the event's distance by the body's scale afterwards: the blocks come out the same at any scale.
        assertEquals(blocks, HelmCameraMath.eventDistance(blocks, 0.5f, 1f) * 0.5f, 1e-3);
        assertEquals(blocks, HelmCameraMath.eventDistance(blocks, 2f, 1f) * 2f, 1e-3);
    }
}
