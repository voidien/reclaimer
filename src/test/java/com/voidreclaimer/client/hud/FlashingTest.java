package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlashingTest {
    @Test
    void aWarningBlinksOnAndOff() {
        assertTrue(Flashing.shown(false, 0, 5));
        assertTrue(Flashing.shown(false, 4, 5));
        assertFalse(Flashing.shown(false, 5, 5), "off for the second half");
        assertTrue(Flashing.shown(false, 10, 5));
    }

    @Test
    void lessFlashingShowsAWarningAllTheTime() {
        for (int ticks = 0; ticks < 40; ticks++) {
            assertTrue(Flashing.shown(true, ticks, 5), "a warning reduced to steady shows at tick " + ticks);
        }
    }

    @Test
    void lessFlashingHoldsRunningLightsAtTheirBrightest() {
        var strobe = new com.voidreclaimer.api.body.LightPattern("strobe", java.util.List.of(0.1f, 0.8f, 0f), 0.05f);
        assertEquals(0.1f, Flashing.light(false, strobe, 0.0));
        assertEquals(0f, Flashing.light(false, strobe, 0.12));
        for (double seconds = 0.0; seconds < 1.0; seconds += 0.05) {
            assertEquals(0.8f, Flashing.light(true, strobe, seconds));
        }
        assertEquals(1f, Flashing.light(true, com.voidreclaimer.api.body.LightPattern.DOUBLE_FLASH, 0.15));
        assertEquals(1f, Flashing.light(true, com.voidreclaimer.api.body.LightPattern.PULSE, 0.0));
        // A slow pattern still blinks: the Beacon's second step is dim.
        assertEquals(0.1f, Flashing.light(true, com.voidreclaimer.api.body.LightPattern.BEACON, 1.5));
        var edge = new com.voidreclaimer.api.body.LightPattern("edge", java.util.List.of(1f, 0f), 0.25f);
        assertEquals(0f, Flashing.light(true, edge, 0.3));
    }

    @Test
    void lessFlashingKeepsTheStaticStill() {
        assertEquals(Flashing.staticSeed(true, 3, 31), Flashing.staticSeed(true, 4, 31), "one pattern every tick");
        assertTrue(Flashing.staticSeed(false, 3, 31) != Flashing.staticSeed(false, 4, 31), "a new pattern each tick");
    }
}
