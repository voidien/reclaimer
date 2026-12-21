package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Coolant Fluid's chill (n1221h-fluid-touch): half powder snow's pace, against vanilla's thaw of two a tick. */
class FluidTouchTest {
    /** Vanilla's thaw for anything not in powder snow, which runs every tick whatever coolant adds. */
    private static int thaw(int frozen) {
        return Math.max(0, frozen - 2);
    }

    @Test
    void fortyTicksInCoolantAreTwentyFrozenTicksAfterTheThaw() {
        int frozen = 0;
        for (int tick = 0; tick < 40; tick++) {
            frozen = thaw(FluidTouch.frozenAfter(frozen, 140, tick));
        }
        assertEquals(20, frozen);
    }

    @Test
    void itStopsWhereTheThawLeavesItFullyFrozen() {
        int frozen = 0;
        for (int tick = 0; tick < 1000; tick++) {
            frozen = thaw(FluidTouch.frozenAfter(frozen, 140, tick));
        }
        assertEquals(140, frozen, "fully frozen is 140 or more, after the thaw");
        assertEquals(142, FluidTouch.frozenAfter(140, 140, 0), "before the thaw it stands two past");
    }

    @Test
    void theThawBeforeItGivesTheSamePace() {
        int frozen = 0;
        for (int tick = 0; tick < 40; tick++) {
            frozen = FluidTouch.frozenAfter(thaw(frozen), 140, tick);
        }
        assertEquals(22, frozen, "the same 20, read before the next thaw takes its two");
    }
}
