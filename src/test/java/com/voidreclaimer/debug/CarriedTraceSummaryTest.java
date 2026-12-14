package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@code /vrclient carriedtrace}'s sum of a carried trace ({@link CarriedTraceSummary}). */
class CarriedTraceSummaryTest {
    @Test
    void aSlideInTheCoastIsTheCoastsDriftNotTheAfter() {
        CarriedTraceSummary sum = new CarriedTraceSummary();
        sum.add(new double[] {1, 0, 0}, true, 10);
        sum.add(new double[] {1, 0, 0.5}, true, 12);
        sum.add(new double[] {1, 0, 2}, true, 9);
        sum.add(new double[] {1, 0, 1.5}, false, 3);
        assertEquals(4, sum.ticks());
        assertEquals(3, sum.coastTicks());
        assertEquals(2.0, sum.coastDrift(), 1e-9, "the most the offset strayed from the first tick's while coasting");
        assertEquals(1.5, sum.afterDrift(), 1e-9, "after the coast, measured from the same first offset");
        assertTrue(sum.line().contains("4 ticks (3 coasting)"), sum.line());
        assertTrue(sum.line().contains("(1.00,0.00,0.00) to (1.00,0.00,1.50)"), sum.line());
        assertTrue(sum.line().contains("up to 12.00 b/s"), sum.line());
    }

    @Test
    void aTickWithNoShipCountsButDoesNotMoveTheOffsets() {
        CarriedTraceSummary sum = new CarriedTraceSummary();
        sum.add(null, true, 0);
        sum.add(new double[] {0, 3, 4}, true, 0);
        sum.add(null, false, 0);
        assertEquals(3, sum.ticks());
        assertEquals(0.0, sum.coastDrift(), 1e-9, "the first offset is the first tick with a ship");
        assertTrue(sum.line().contains("2 with no ship"), sum.line());
    }

    @Test
    void nothingTracedSaysSo() {
        assertEquals("no tick traced", new CarriedTraceSummary().line());
    }
}
