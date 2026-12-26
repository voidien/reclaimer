package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** How much a holder says goes across in a second. */
class DockRateTest {
    @Test
    void aSteadyFlowReadsAsASecondOfItAndAStoppedOneAsNothing() {
        DockRate rate = new DockRate();
        for (int tick = 100; tick < 145; tick++) {
            rate.add(tick, 10);
        }
        assertEquals(200, rate.perSecond(145), "a second's worth, though this second has only begun");
        assertEquals(50, rate.perSecond(160), "the second after the last push");
        assertEquals(0, rate.perSecond(180), "a second later");
    }

    @Test
    void aPauseLongerThanASecondIsNotCountedIn() {
        DockRate rate = new DockRate();
        rate.add(100, 500);
        rate.add(200, 30);
        assertEquals(30, rate.perSecond(201));
        rate.clear();
        assertEquals(0, rate.perSecond(201));
    }
}
