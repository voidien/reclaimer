package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A bearing is pushed out to the screen's border along its way from the middle, keeping the margins. */
class EdgeBearingTest {
    private static final int W = 400;
    private static final int H = 300;
    private static final int M = 24;
    private static final int B = 72;

    @Test
    void aPointInViewIsPushedOutToTheBorder() {
        EdgeBearing.Bearing right = EdgeBearing.of(250, 150, W, H, M, B);
        assertEquals(new EdgeBearing.Bearing(W - M, 150, 0.0), right, "straight right, to the right edge");
        EdgeBearing.Bearing up = EdgeBearing.of(200, 100, W, H, M, B);
        assertEquals(200, up.x());
        assertEquals(M, up.y(), "straight up, to the top margin");
        assertEquals(-Math.PI / 2, up.angle(), 1.0E-9);
        EdgeBearing.Bearing down = EdgeBearing.of(200, 200, W, H, M, B);
        assertEquals(H - B, down.y(), "straight down, clear of the hotbar");
    }

    @Test
    void aDiagonalMeetsTheNearerBorder() {
        // Up and to the right at 45 degrees: the top margin is 126 from the middle, the side 176, so it meets the top.
        EdgeBearing.Bearing bearing = EdgeBearing.of(210, 140, W, H, M, B);
        assertEquals(M, bearing.y());
        assertEquals(200 + 126, bearing.x());
        assertEquals(-Math.PI / 4, bearing.angle(), 1.0E-9);
    }

    @Test
    void aPointAtTheBorderStaysAndTheMiddleGoesToTheTop() {
        assertEquals(new EdgeBearing.Bearing(M, 150, Math.PI), EdgeBearing.of(M, 150, W, H, M, B));
        EdgeBearing.Bearing middle = EdgeBearing.of(200, 150, W, H, M, B);
        assertEquals(200, middle.x());
        assertEquals(M, middle.y());
    }
}
