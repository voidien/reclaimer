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
}
