package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OreProspectorTest {
    @Test
    void thePingQuickensAsTheVeinComesCloser() {
        assertEquals(60, OreProspector.pingTicks(128.0, 128), "at the edge of its reach");
        assertEquals(8, OreProspector.pingTicks(0.0, 128), "on top of a vein");
        int last = Integer.MAX_VALUE;
        for (double distance = 128.0; distance >= 0.0; distance -= 8.0) {
            int ticks = OreProspector.pingTicks(distance, 128);
            assertTrue(ticks < last, "no quicker at " + distance + ": " + ticks + " after " + last);
            last = ticks;
        }
    }

    @Test
    void aMarkPastTheReachPingsAtTheSlowest() {
        assertEquals(60, OreProspector.pingTicks(500.0, 128));
    }
}
