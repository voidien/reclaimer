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
    void lessFlashingKeepsTheStaticStill() {
        assertEquals(Flashing.staticSeed(true, 3, 31), Flashing.staticSeed(true, 4, 31), "one pattern every tick");
        assertTrue(Flashing.staticSeed(false, 3, 31) != Flashing.staticSeed(false, 4, 31), "a new pattern each tick");
    }
}
