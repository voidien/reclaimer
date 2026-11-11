package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class SpeedMatchTest {
    @Test
    void theGapIsBetweenTheNearestFacesAndNothingWhereBoxesOverlap() {
        // Three blocks apart on X and four on Z, overlapping on Y: five apart.
        assertEquals(5.0, SpeedMatch.gap(0, 2, 5, 9, 0, 2, 1, 3, 0, 2, 6, 8), 1.0E-9);
        // The same the other way round.
        assertEquals(5.0, SpeedMatch.gap(5, 9, 0, 2, 1, 3, 0, 2, 6, 8, 0, 2), 1.0E-9);
        assertEquals(0.0, SpeedMatch.gap(0, 2, 1, 3, 0, 2, 1, 3, 0, 2, 1, 3), 1.0E-9);
    }

    @Test
    void aMatchIsPickedInsideTheRangeAndKeptSomeWayPastIt() {
        assertTrue(SpeedMatch.inRange(100.0, 128.0, false));
        assertFalse(SpeedMatch.inRange(130.0, 128.0, false));
        assertTrue(SpeedMatch.inRange(130.0, 128.0, true));
        assertFalse(SpeedMatch.inRange(128.0 * SpeedMatch.KEEP + 1.0, 128.0, true));
        assertFalse(SpeedMatch.inRange(0.0, 0.0, false), "a range of nothing turns matching off");
    }

    @Test
    void theDriftIsMeasuredFromTheMatchedVessel() {
        Vector3d drift = SpeedMatch.drift(new Vector3d(0, 0, -3), new Vector3d(0, 0, -2));
        assertEquals(new Vector3d(0, 0, -1), drift);
        assertEquals(new Vector3d(1, 2, 3), SpeedMatch.drift(new Vector3d(1, 2, 3), new Vector3d()));
    }
}
