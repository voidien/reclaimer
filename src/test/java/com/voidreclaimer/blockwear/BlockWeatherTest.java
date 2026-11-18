package com.voidreclaimer.blockwear;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@link BlockWeather#wears}: a random tick wears a block as often as the chance times the drizzle there. */
class BlockWeatherTest {
    @Test
    void aRollUnderTheChanceTimesTheDrizzleWears() {
        assertTrue(BlockWeather.wears(0.04, 0.05, 1f));
        assertFalse(BlockWeather.wears(0.06, 0.05, 1f));
        assertTrue(BlockWeather.wears(0.02, 0.05, 0.5f));
        assertFalse(BlockWeather.wears(0.03, 0.05, 0.5f));
    }

    @Test
    void noDrizzleNeverWears() {
        assertFalse(BlockWeather.wears(0.0, 0.05, 0f));
        assertFalse(BlockWeather.wears(0.0, 1.0, 0f));
        assertFalse(BlockWeather.wears(0.0, 0.0, 1f));
    }
}
