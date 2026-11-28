package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Where the look for a hull leaves a ship's block it passes, its glass ({@code Ships.leavesCube}, 2026-11-28). */
class HullLookTest {
    @Test
    void aRayStraightThroughACubeLeavesAtItsFarFace() {
        // From y 0 to y 10 through the cube from y 3 to 4: in at 0.3 of the way, out at 0.4.
        assertEquals(0.4, Ships.leavesCube(0.5, 0.5, 0, 0.0, 10.0, 3, 0.5, 0.5, 0), 1.0e-9);
    }

    @Test
    void aRayThatStartsInsideLeavesWhereItComesOut() {
        assertEquals(0.05, Ships.leavesCube(0.5, 0.5, 0, 3.5, 13.5, 3, 0.5, 0.5, 0), 1.0e-9);
    }

    @Test
    void aSlantedRayLeavesByTheSideItCrosses() {
        // Across x from 0.5 to 2.5 while y climbs 0 to 2, in the cube at the origin: out through x = 1 at a quarter of the way.
        assertEquals(0.25, Ships.leavesCube(0.5, 2.5, 0, 0.0, 2.0, 0, 0.5, 0.5, 0), 1.0e-9);
    }

    @Test
    void aRayThatMissesTheCubeLeavesNowhere() {
        assertTrue(Double.isNaN(Ships.leavesCube(1.5, 1.5, 0, 0.0, 10.0, 3, 0.5, 0.5, 0)), "a ray beside the cube met it");
        assertTrue(Double.isNaN(Ships.leavesCube(0.5, 0.5, 0, 0.0, 2.0, 3, 0.5, 0.5, 0)), "a ray that ends below the cube met it");
        assertTrue(Double.isNaN(Ships.leavesCube(0.5, 0.5, 0, 0.0, 10.0, 3, 0.5, 0.5, 5)), "a ray in front of the cube met it");
    }
}
