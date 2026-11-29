package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@code /vrclient blackholes}' lines: where a black hole is drawn, how big and how bright, as {@link BlackHoleFar} draws it. */
class BlackHoleReadoutTest {
    /** One pixel's height as a share of the distance. */
    private static final double PIXEL = 0.001;

    @Test
    void aBlackHoleInsideTheShownShareIsAtItsTruePlace() {
        String line = BlackHoleReadout.line(1, 100, 64, -200, 24, 8000, 150, 154, PIXEL);
        assertTrue(line.startsWith("1. 100, 64, -200: edge 24.0 b, 150 b away, sight 8000"), line);
        assertTrue(line.contains(", at its true place"), line);
        assertFalse(line.contains("nearer"), line);
    }

    @Test
    void aFarBlackHoleIsDrawnNearerByTheShareOfItsDistance() {
        String line = BlackHoleReadout.line(2, 0, 0, 0, 24, 8000, 1854, 154, PIXEL);
        assertTrue(line.contains(", drawn nearer at 154 b (x0.083)"), line);
    }

    @Test
    void theShadowIsItsTrueRadiusInPixelsAboveTheFloor() {
        // 24 blocks at 2,400 blocks is a hundredth of the distance: ten pixels of a thousandth each.
        String line = BlackHoleReadout.line(1, 0, 0, 0, 24, 8000, 2400, 154, PIXEL);
        assertTrue(line.contains(", shadow 10.0 px round"), line);
        assertFalse(line.contains("floor"), line);
        assertFalse(line.contains("brightness"), line);
        assertFalse(line.contains("fading"), line);
    }

    @Test
    void aSpeckHeldAtTheFloorSaysSoAndIsDimmed() {
        // Its glow, three edge radii, is 1.5 px true: held at 3 px, so the shadow is drawn 1 px round and dimmed to half.
        String line = BlackHoleReadout.line(1, 0, 0, 0, 8, 20000, 16000, 154, PIXEL);
        assertTrue(line.contains(", shadow 1.0 px round (held at the floor, true 0.50 px)"), line);
        assertTrue(line.contains(", brightness 0.50"), line);
    }

    @Test
    void oneAtTheEdgeOfItsSightIsFadingIn() {
        String line = BlackHoleReadout.line(1, 0, 0, 0, 24, 8000, 7600, 154, PIXEL);
        assertTrue(line.contains(", fading in 0.50"), line);
    }

    @Test
    void oneNotDrawnSaysWhy() {
        assertTrue(BlackHoleReadout.line(1, 0, 0, 0, 24, 8000, 9000, 154, PIXEL).endsWith(", past its sight: not drawn"));
        assertTrue(BlackHoleReadout.line(1, 0, 0, 0, 24, 8000, 2400, 0, 0).endsWith(", not drawn yet"));
    }

    @Test
    void theHeadingCountsTheListAndSaysWhenNoneIsDrawn() {
        assertEquals("No black hole in sight", BlackHoleReadout.heading(0, true));
        assertEquals("1 black hole in sight", BlackHoleReadout.heading(1, true));
        assertEquals("3 black holes in sight, and none is drawn outside deep space", BlackHoleReadout.heading(3, false));
    }
}
