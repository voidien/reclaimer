package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link SignalArc}: a scanner mark's bearing on the Signal Mapper, an arc that narrows as the body closes in. */
class SignalArcTest {
    private static final int SIZE = 64;
    private static final double RIM = 29.0;

    @Test
    void theArcNarrowsAsTheBodyClosesIn() {
        assertEquals(SignalArc.WIDEST, SignalArc.halfWidth(12_000, 12_000), 1e-9, "at the scanner's range");
        assertEquals(SignalArc.WIDEST, SignalArc.halfWidth(50_000, 12_000), 1e-9, "past it");
        assertEquals(SignalArc.NARROWEST, SignalArc.halfWidth(0, 12_000), 1e-9, "at the wreck: never a pin");
        assertEquals((SignalArc.WIDEST + SignalArc.NARROWEST) / 2, SignalArc.halfWidth(6_000, 12_000), 1e-9, "half way");
        double last = Double.MAX_VALUE;
        for (int d = 12_000; d >= 0; d -= 500) {
            double here = SignalArc.halfWidth(d, 12_000);
            assertTrue(here < last, "narrower at " + d);
            last = here;
        }
    }

    @Test
    void theArcPointsAtTheWreckOnTheRim() {
        // Due east: the arc's middle pixel is on the map's right side, level with its middle.
        List<SignalArc.Pixel> east = SignalArc.pixels(1_000, 0, 10, SIZE, RIM);
        SignalArc.Pixel middle = east.get(east.size() / 2);
        assertNear(SIZE / 2 + RIM, middle.x(), "east x");
        assertNear(SIZE / 2, middle.y(), "east y");
        // Due north (negative south): the middle is at the top.
        List<SignalArc.Pixel> north = SignalArc.pixels(0, -1_000, 10, SIZE, RIM);
        SignalArc.Pixel top = north.get(north.size() / 2);
        assertNear(SIZE / 2, top.x(), "north x");
        assertNear(SIZE / 2 - RIM, top.y(), "north y");
        for (SignalArc.Pixel pixel : east) {
            double r = Math.hypot(pixel.x() + 0.5 - SIZE / 2.0, pixel.y() + 0.5 - SIZE / 2.0);
            assertTrue(Math.abs(r - RIM) < 1.5, "on the rim: " + pixel);
        }
    }

    /** Within a pixel: the middle pixel's angle is a step off the bearing at most, and pixels round down. */
    private static void assertNear(double expected, int pixel, String what) {
        assertTrue(Math.abs(pixel - expected) <= 1.0, what + ": " + pixel + " for " + expected);
    }

    @Test
    void aWiderArcHasMorePixelsAndNoneTwice() {
        List<SignalArc.Pixel> narrow = SignalArc.pixels(500, 300, SignalArc.NARROWEST, SIZE, RIM);
        List<SignalArc.Pixel> wide = SignalArc.pixels(500, 300, SignalArc.WIDEST, SIZE, RIM);
        assertTrue(wide.size() > 3 * narrow.size(), narrow.size() + " then " + wide.size());
        assertEquals(wide.size(), new HashSet<>(wide).size(), "no pixel twice");
        // About the arc's length: 80 degrees of a circle of 29 pixels is about 40 pixels.
        assertTrue(wide.size() >= 30 && wide.size() <= 50, "pixels: " + wide.size());
    }

    @Test
    void nothingRightOnTopOfTheBody() {
        assertTrue(SignalArc.pixels(0, 0, 10, SIZE, RIM).isEmpty());
    }
}
