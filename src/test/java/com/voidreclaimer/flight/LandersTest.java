package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.ModuleStats;
import org.junit.jupiter.api.Test;

class LandersTest {
    private static final ModuleStats.Lander LANDER = new ModuleStats.Lander(24f, 3f);
    private static final double TOP = 0.5;

    @Test
    void atTheBrakeHeightAndUpTheFallIsFree() {
        assertEquals(TOP, Landers.fastestFall(24.0, LANDER, TOP), 1e-6);
        assertEquals(TOP, Landers.fastestFall(200.0, LANDER, TOP), 1e-6);
    }

    @Test
    void atTheGroundItMeetsTheTouchdownSpeed() {
        assertEquals(0.15, Landers.fastestFall(0.0, LANDER, TOP), 1e-6);
    }

    @Test
    void itEasesInBetween() {
        double high = Landers.fastestFall(18.0, LANDER, TOP);
        double low = Landers.fastestFall(6.0, LANDER, TOP);
        assertTrue(high > low && low > 0.15 && high < TOP, high + " and " + low);
    }

    @Test
    void aBodySlowerThanTheTouchdownIsNotPushedDown() {
        assertEquals(0.15, Landers.fastestFall(12.0, LANDER, 0.1), 1e-6);
    }
}
