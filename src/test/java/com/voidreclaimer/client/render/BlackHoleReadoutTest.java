package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@code /vrclient blackholes}' lines: where a black hole is drawn, how big and how bright, as {@link BlackHoleFar} draws it. */
class BlackHoleReadoutTest {
    /** One pixel's height as a share of the distance. */
    private static final double PIXEL = 0.001;
    /** The far plane at a render distance of 12 chunks: four render distances. */
    private static final double FAR = 4 * 12 * 16;

    @Test
    void aBlackHoleWithinTwoRenderDistancesIsAtItsTrueDepth() {
        String line = BlackHoleReadout.line(1, 100, 64, -200, 24, 8000, 384, FAR, PIXEL);
        assertTrue(line.startsWith("1. 100, 64, -200: edge 24.0 b, 384 b away, sight 8000"), line);
        assertTrue(line.contains(", at its true depth"), line);
        assertFalse(line.contains("drawn in"), line);
    }

    @Test
    void aFarBlackHoleIsDrawnInPastTheChunks() {
        // 384 + 345.6 (1 - e^-(1470 / 345.6)) = 724.7
        String line = BlackHoleReadout.line(2, 0, 0, 0, 24, 8000, 1854, FAR, PIXEL);
        assertTrue(line.contains(", drawn in at 725 b, past the chunks"), line);
    }

    @Test
    void theShadowIsItsTrueRadiusInPixelsAboveTheFloor() {
        // 24 blocks at 2,400 blocks is a hundredth of the distance: ten pixels of a thousandth each.
        String line = BlackHoleReadout.line(1, 0, 0, 0, 24, 8000, 2400, FAR, PIXEL);
        assertTrue(line.contains(", shadow 10.0 px round"), line);
        assertFalse(line.contains("floor"), line);
        assertFalse(line.contains("brightness"), line);
        assertFalse(line.contains("fading"), line);
    }

    @Test
    void aSpeckHeldAtTheFloorSaysSoAndIsDimmed() {
        // Its glow, three edge radii, is 1.5 px true: held at 3 px, so the shadow is drawn 1 px round and dimmed to half.
        String line = BlackHoleReadout.line(1, 0, 0, 0, 8, 20000, 16000, FAR, PIXEL);
        assertTrue(line.contains(", shadow 1.0 px round (held at the floor, true 0.50 px)"), line);
        assertTrue(line.contains(", brightness 0.50"), line);
    }

    @Test
    void oneAtTheEdgeOfItsSightIsFadingIn() {
        String line = BlackHoleReadout.line(1, 0, 0, 0, 24, 8000, 7600, FAR, PIXEL);
        assertTrue(line.contains(", fading in 0.50"), line);
    }

    @Test
    void oneNotDrawnSaysWhy() {
        assertTrue(BlackHoleReadout.line(1, 0, 0, 0, 24, 8000, 9000, FAR, PIXEL).endsWith(", past its sight: not drawn"));
        assertTrue(BlackHoleReadout.line(1, 0, 0, 0, 24, 8000, 2400, 0, 0).endsWith(", not drawn yet"));
    }

    @Test
    void theHeadingCountsTheListAndSaysWhenNoneIsDrawn() {
        assertEquals("No black hole in sight", BlackHoleReadout.heading(0, true));
        assertEquals("1 black hole in sight", BlackHoleReadout.heading(1, true));
        assertEquals("3 black holes in sight, and none is drawn outside deep space", BlackHoleReadout.heading(3, false));
    }

    @Test
    void theLineEndsWithWhichWayTheDiskLiesAndTurns() {
        assertEquals(", disk yaw 90\u00b0, tilt 4\u00b0, turning clockwise from above",
                BlackHoleReadout.disk(new com.voidreclaimer.blackhole.BlackHoleDisk(90, 4, 1)));
        assertEquals(", disk yaw 315\u00b0, tilt 12\u00b0, turning anticlockwise from above",
                BlackHoleReadout.disk(new com.voidreclaimer.blackhole.BlackHoleDisk(-45, 12, -1)));
    }

    @Test
    void theCostLinesSayWhatWasDrawnAndWhatWasLeftOut() {
        assertEquals("Last frame: 12 drawn, 3 out of view, 2 draw calls, 840 quads, 85 \u00b5s", BlackHoleReadout.frame(12, 3, 2, 840, 85));
        assertEquals(", 24 segments", BlackHoleReadout.drawnAs(false, 24));
        assertEquals(", out of view: not drawn", BlackHoleReadout.drawnAs(true, 24));
        assertEquals("Full look: 64 segments, 6 rings, 192 motes, 960 quads, 5 draw calls, 120 \u00b5s",
                BlackHoleReadout.look(false, 64, 6, 192, 960, 5, 120));
        assertEquals("Full look: 64 segments, 6 rings, 0 motes, 768 quads, 3 draw calls, 90 \u00b5s",
                BlackHoleReadout.look(false, 64, 6, 0, 768, 3, 90));
        assertEquals("Full look: out of view, not drawn", BlackHoleReadout.look(true, 64, 6, 192, 960, 5, 120));
    }

    @Test
    void theLineSaysHowMuchOfTheFullLookItShows() {
        assertEquals("", BlackHoleReadout.weight(0));
        assertEquals(", the full look at 0.45", BlackHoleReadout.weight(0.45));
        assertEquals(", the full look", BlackHoleReadout.weight(1));
    }

    @Test
    void theLineSaysHowFarAOneJustComeHasFadedIn() {
        assertEquals("", BlackHoleReadout.coming(1));
        assertEquals(", coming in 0.40", BlackHoleReadout.coming(0.4));
        // A share between 0 and 1 never reads as either: a fade a hair short of done is not "1.00", a weight just begun not "0.00".
        assertEquals(", coming in 0.99", BlackHoleReadout.coming(0.996));
        assertEquals(", the full look at 0.01", BlackHoleReadout.weight(0.0008));
        assertEquals(", the full look at 0.99", BlackHoleReadout.weight(0.997));
    }
}
