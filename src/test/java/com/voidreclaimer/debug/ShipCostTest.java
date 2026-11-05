package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShipCostTest {
    private static final double EPS = 1.0E-9;

    @Test
    void theWindowAveragesItsTicksAndKeepsTheSlowest() {
        ShipCost.Window window = new ShipCost.Window();
        window.add(10_000_000L, 2_000_000L, 1);
        window.add(30_000_000L, 6_000_000L, 3);
        ShipCost.Summary s = window.summary();
        assertEquals(2, s.ticks());
        assertEquals(20.0, s.tickMean(), EPS);
        assertEquals(30.0, s.tickMax(), EPS);
        assertEquals(4.0, s.physicsMean(), EPS);
        assertEquals(6.0, s.physicsMax(), EPS);
        assertEquals(2.0, s.stepsPerTick(), EPS);
        assertEquals(0.2, s.share(), EPS);
    }

    @Test
    void theWindowForgetsItsOldestTicks() {
        ShipCost.Window window = new ShipCost.Window();
        window.add(1_000_000_000L, 0L, 0);
        for (int i = 0; i < ShipCost.Window.SIZE; i++) {
            window.add(5_000_000L, 1_000_000L, 1);
        }
        ShipCost.Summary s = window.summary();
        assertEquals(ShipCost.Window.SIZE, s.ticks());
        assertEquals(5.0, s.tickMax(), EPS, "the slow first tick has gone");
        assertEquals(0.2, s.share(), EPS);
    }

    @Test
    void anEmptyWindowSaysNothing() {
        ShipCost.Summary s = new ShipCost.Window().summary();
        assertEquals(0, s.ticks());
        assertEquals(0.0, s.share(), EPS);
    }
}
