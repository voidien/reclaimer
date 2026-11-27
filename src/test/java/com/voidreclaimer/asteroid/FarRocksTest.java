package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FarRocksTest {
    @Test
    void onlyHeightsMoreThanTheMarginPastTheTopOrBottomCount() {
        assertTrue(FarRocks.past(2_545.0, -2_032, 2_032, 512), "513 past the top");
        assertTrue(FarRocks.past(-2_545.0, -2_032, 2_032, 512), "513 past the bottom");
        assertFalse(FarRocks.past(2_544.0, -2_032, 2_032, 512), "exactly the margin past the top");
        assertFalse(FarRocks.past(-2_544.0, -2_032, 2_032, 512), "exactly the margin past the bottom");
        assertFalse(FarRocks.past(0.0, -2_032, 2_032, 512), "inside the world");
        assertFalse(FarRocks.past(59_318.0, -2_032, 2_032, 0), "a margin of 0 removes none");
    }
}
