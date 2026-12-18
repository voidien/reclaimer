package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The camera's turn and zoom (cam-turn): the clamps a computer's asks go through, and the easing each game draws. */
class CameraTurnTest {
    @Test
    void aTurnIsKeptWithinSixtyDegreesEachWayAndTheZoomWithinOneToFour() {
        assertEquals(60f, CameraTurn.clampTurn(90));
        assertEquals(-60f, CameraTurn.clampTurn(-400));
        assertEquals(25.5f, CameraTurn.clampTurn(25.5));
        assertEquals(0f, CameraTurn.clampTurn(Double.NaN));
        assertEquals(1f, CameraTurn.clampZoom(0.2));
        assertEquals(4f, CameraTurn.clampZoom(10));
        assertEquals(2.5f, CameraTurn.clampZoom(2.5));
        assertEquals(1f, CameraTurn.clampZoom(Double.NaN));
    }

    @Test
    void zoomNarrowsTheViewByItsFactor() {
        assertEquals(70.0, CameraTurn.fov(70.0, 1.0), 1e-9);
        double half = Math.tan(Math.toRadians(CameraTurn.fov(70.0, 4.0)) / 2.0);
        assertEquals(Math.tan(Math.toRadians(35.0)) / 4.0, half, 1e-9, "4x shows a quarter of the view across");
    }

    @Test
    void aTurnEasesAtThirtyDegreesASecondAndSettlesOnItsTarget() {
        // Far from the target it goes at the full rate: 30 degrees in a second, in frames of a 60th.
        float shown = 0f;
        for (int frame = 0; frame < 60; frame++) {
            shown = CameraTurn.easeAngle(shown, 60f, 1.0 / 60);
        }
        assertEquals(30f, shown, 0.01f, "a second's turn toward a far target");
        // It slows near the end, and still arrives, never past it.
        float before = shown;
        int frames = 0;
        float last = 0f;
        while (shown != 60f && frames < 600) {
            float next = CameraTurn.easeAngle(shown, 60f, 1.0 / 60);
            assertTrue(next <= 60f && next > shown, "the turn went back or past its target: " + next);
            last = next - shown;
            shown = next;
            frames++;
        }
        assertEquals(60f, shown, "the turn never arrived");
        assertTrue(last < 0.5f * 0.5f && frames > 60, "the turn did not slow before its target: " + frames + " frames for " + (60f - before) + " degrees");
        assertEquals(-12f, CameraTurn.easeAngle(-10f, -40f, 1.0 / 15), 1e-4f, "toward a target the other way, at the rate");
        assertEquals(5f, CameraTurn.easeAngle(5f, 20f, 0), "no time, no turn");
    }

    @Test
    void theZoomEasesADoublingASecond() {
        float shown = 1f;
        for (int frame = 0; frame < 60; frame++) {
            shown = CameraTurn.easeZoom(shown, 4f, 1.0 / 60);
        }
        assertEquals(2f, shown, 0.01f, "one doubling in a second");
        for (int frame = 0; frame < 600; frame++) {
            shown = CameraTurn.easeZoom(shown, 4f, 1.0 / 60);
        }
        assertEquals(4f, shown, 1e-4f);
        assertEquals(1f, CameraTurn.easeZoom(1.01f, 1f, 1.0), 1e-6f);
    }

    @Test
    void ccGetsBackTheNumberItGaveNotTheFloatsNearestDouble() {
        assertEquals(15.3, CameraTurn.forLua(15.3f));
        assertEquals(1.1, CameraTurn.forLua(CameraTurn.clampZoom(1.1f)));
        assertEquals(-60.0, CameraTurn.forLua(CameraTurn.clampTurn(-75f)));
    }
}
