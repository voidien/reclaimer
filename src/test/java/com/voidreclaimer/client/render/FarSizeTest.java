package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A far black hole is drawn at its true size but never under a few pixels, dimmer the farther under, and fades out at its sight's end. */
class FarSizeTest {
    /** One pixel of a 1080-pixel screen at a 70 degree field of view, as a share of the distance. */
    private static final double PIXEL = 2.0 * Math.tan(Math.toRadians(35)) / 1080;

    @Test
    void nearEnoughItIsItsTrueSize() {
        assertEquals(0.1, FarSize.share(100, 1_000, PIXEL, 3), 1e-12);
        assertEquals(1.0, FarSize.dimming(100, 1_000, PIXEL, 3, 0.35), 1e-12);
    }

    @Test
    void farOffItIsNeverUnderTheFloor() {
        assertEquals(PIXEL * 3, FarSize.share(1, 100_000, PIXEL, 3), 1e-15);
        for (double distance = 10; distance < 1e7; distance *= 1.7) {
            assertTrue(FarSize.share(24, distance, PIXEL, 3) >= PIXEL * 3, "under three pixels at " + distance);
        }
        // A large one's glow at its 16,000 blocks is over the floor; a small one's at 4,000 too: both clear marks at 1080 rows.
        assertTrue(192.0 / 16_000 > PIXEL * 3 && 24.0 / 4_000 > PIXEL * 3);
    }

    @Test
    void oneHeldAtTheFloorIsDimmerTheFartherUnderItIs() {
        double half = FarSize.dimming(PIXEL * 1.5 * 1_000, 1_000, PIXEL, 3, 0.35);
        assertEquals(0.5, half, 1e-9);
        assertEquals(0.35, FarSize.dimming(1, 1_000_000, PIXEL, 3, 0.35), 1e-12, "never dimmer than the dimmest");
    }

    @Test
    void itFadesOutOverTheLastTenthOfItsSight() {
        assertEquals(1.0, FarSize.fade(4_000, 8_000, 0.1), 1e-12);
        assertEquals(1.0, FarSize.fade(7_200, 8_000, 0.1), 1e-12);
        assertEquals(0.5, FarSize.fade(7_600, 8_000, 0.1), 1e-12);
        assertEquals(0.0, FarSize.fade(8_000, 8_000, 0.1), 1e-12);
        assertEquals(0.0, FarSize.fade(9_000, 8_000, 0.1), 1e-12);
        assertEquals(0.0, FarSize.fade(10, 0, 0.1), 1e-12, "a sight of 0 is never seen from afar");
    }

    /** The far plane at a render distance of 12 chunks: four render distances. */
    private static final double FAR = 4 * 12 * 16;

    @Test
    void withinTwoRenderDistancesAPointIsDrawnWhereItIs() {
        for (double distance = 0; distance <= FAR / 2; distance += 7.5) {
            assertEquals(distance, FarSize.depth(distance, FAR), 1e-12);
        }
        assertEquals(1.0, FarSize.squeeze(100, FAR), 1e-12);
        assertEquals(1.0, FarSize.squeeze(0, FAR), 1e-12);
    }

    @Test
    void pastThatItIsPulledInFartherTheFartherItIsAndNeverPastTheFarPlane() {
        double last = FarSize.depth(FAR / 2, FAR);
        for (double distance = FAR / 2 + 1; distance < 10_000; distance *= 1.01) {
            double drawn = FarSize.depth(distance, FAR);
            assertTrue(drawn > last, "not drawn farther at " + distance);
            assertTrue(drawn >= FAR / 2 && drawn <= 0.95 * FAR, "drawn at " + drawn + " for " + distance);
            last = drawn;
        }
        for (double distance = 10_000; distance < 1e9; distance *= 3) {
            double drawn = FarSize.depth(distance, FAR);
            assertTrue(drawn >= last && drawn <= 0.95 * FAR, "drawn at " + drawn + " for " + distance);
            last = drawn;
        }
    }

    @Test
    void itMeetsTheTrueDepthAtTheSameSlope() {
        double from = FAR / 2, step = 1e-3;
        assertEquals(1.0, (FarSize.depth(from, FAR) - FarSize.depth(from - step, FAR)) / step, 1e-9);
        assertEquals(1.0, (FarSize.depth(from + step, FAR) - FarSize.depth(from, FAR)) / step, 1e-3);
    }

    @Test
    void aPointPulledInKeepsItsDirectionSoItsPixel() {
        double x = 1200, y = -340, z = 2500;
        double k = FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), FAR);
        assertTrue(k < 1, "not pulled in");
        assertEquals(FarSize.depth(Math.sqrt(x * x + y * y + z * z), FAR), Math.sqrt(x * x + y * y + z * z) * k, 1e-9);
    }

    @Test
    void aFarDiscsSegmentsKeepItsEdgeWithinHalfAPixelFromEightToFortyEight() {
        int last = 0;
        for (double pixels = 0; pixels <= 3000; pixels += 0.5) {
            int n = FarSize.segments(pixels);
            assertTrue(n >= last, "at " + pixels + " px");
            assertTrue(n >= 8 && n <= 48, n + " at " + pixels + " px");
            if (n < 48) {
                assertTrue(pixels * (1 - Math.cos(Math.PI / n)) <= 0.5 + 1e-9, n + " strays at " + pixels + " px");
            }
            if (n > 8) {
                // And no fewer would do.
                assertTrue(pixels * (1 - Math.cos(Math.PI / (n - 1))) > 0.5, (n - 1) + " would do at " + pixels + " px");
            }
            last = n;
        }
        // The floor's 3-pixel speck, and a big disc close in.
        assertEquals(8, FarSize.segments(3));
        assertEquals(48, FarSize.segments(300));
        assertEquals(8, FarSize.segments(0));
        assertEquals(8, FarSize.segments(Double.NaN));
    }

    @Test
    void aBlackHoleJustComeFadesInSmoothlyOverItsTicks() {
        assertEquals(0, FarSize.appear(0, 10, 1));
        assertEquals(1, FarSize.appear(10, 10, 1));
        assertEquals(1, FarSize.appear(50, 10, 1));
        assertEquals(0.5, FarSize.appear(5, 10, 1), 1e-12);
        assertEquals(0, FarSize.appear(-3, 10, 1));
        double last = 0;
        for (double ticks = 0; ticks <= 12; ticks += 0.01) {
            double shown = FarSize.appear(ticks, 10, 1);
            assertTrue(shown >= last && shown - last < 0.002, "at " + ticks + ": " + last + " to " + shown);
            last = shown;
        }
    }

    @Test
    void oneThatCameAtItsSightsEdgeIsNotFadedTwice() {
        // Already fading in at its sight's edge when it came: that fade brings it in, so this one shows it whole at once.
        assertEquals(1, FarSize.appear(0, 10, 0.3));
        assertEquals(1, FarSize.appear(0, 10, 0));
        assertEquals(1, FarSize.appear(4, 10, 0.999));
    }
}
