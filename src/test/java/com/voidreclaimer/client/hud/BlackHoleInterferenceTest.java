package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@link BlackHoleInterference}: the static and crackle grow with a black hole's pull, from nothing at its reach to full at its edge. */
class BlackHoleInterferenceTest {
    private static final double EDGE = 50.0;
    private static final double REACH = 200.0;

    @Test
    void nothingOutOfReachOrWithNoHoleNear() {
        assertEquals(0.0, BlackHoleInterference.strength(REACH, EDGE, REACH), "at the reach");
        assertEquals(0.0, BlackHoleInterference.strength(REACH + 20, EDGE, REACH), "just beyond it");
        assertEquals(0.0, BlackHoleInterference.strength(REACH + 500, EDGE, REACH), "far beyond it");
        assertEquals(0.0, BlackHoleInterference.strength(10, 0.0, 0.0), "no hole near");
    }

    @Test
    void fullAtAndInsideTheEdge() {
        assertEquals(1.0, BlackHoleInterference.strength(EDGE, EDGE, REACH));
        assertEquals(1.0, BlackHoleInterference.strength(EDGE * 0.6, EDGE, REACH));
        assertEquals(1.0, BlackHoleInterference.strength(EDGE / 4, EDGE, REACH));
    }

    @Test
    void itFollowsThePull() {
        // At twice the edge the pull is a quarter of the edge's, at four times (the reach) a sixteenth: (1/4 - 1/16) / (1 - 1/16).
        assertEquals(0.2, BlackHoleInterference.strength(2 * EDGE, EDGE, REACH), 1e-9);
        double last = 0.0;
        for (double d = REACH - 1; d > EDGE; d -= 1) {
            double here = BlackHoleInterference.strength(d, EDGE, REACH);
            assertTrue(here > last, "stronger closer in, at " + d);
            last = here;
        }
    }

    @Test
    void theSpecksGrowWithItAndAreCapped() {
        assertEquals(0, BlackHoleInterference.specks(0.0, 480, 270));
        int faint = BlackHoleInterference.specks(0.1, 480, 270);
        int strong = BlackHoleInterference.specks(0.3, 480, 270);
        assertTrue(faint > 0 && strong > faint, faint + " then " + strong);
        assertEquals(BlackHoleInterference.MOST_SPECKS, BlackHoleInterference.specks(1.0, 1920, 1080));
    }
}
