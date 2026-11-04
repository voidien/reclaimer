package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LightPowerTest {
    private static final int PER_TICK = 1;

    @Test
    void aLightShinesOnlyOnAWholeStepsPower() {
        assertTrue(LightPower.shines(true, false, LightPower.STEP * PER_TICK, PER_TICK));
        assertFalse(LightPower.shines(true, false, LightPower.STEP * PER_TICK - 1, PER_TICK));
        assertFalse(LightPower.shines(true, false, 0, PER_TICK));
    }

    @Test
    void switchedOffOrHeldByRedstoneItStaysDarkWhateverItHolds() {
        assertFalse(LightPower.shines(false, false, 400, PER_TICK));
        assertFalse(LightPower.shines(true, true, 400, PER_TICK));
    }

    @Test
    void powerRunsDownhillByHalfTheDifference() {
        assertEquals(100, LightPower.share(400, 200, 1000));
        assertEquals(0, LightPower.share(200, 400, 1000), "never uphill");
        assertEquals(0, LightPower.share(201, 200, 1000), "a light one ahead keeps it, so two lights never trade a unit back and forth");
        assertEquals(30, LightPower.share(400, 0, 30), "no more than the other has room for");
    }

    @Test
    void aRowEvensOutAndLosesNothing() {
        int[] row = {400, 0, 0, 0};
        for (int step = 0; step < 40; step++) {
            for (int i = 0; i < row.length - 1; i++) {
                int moved = LightPower.share(row[i], row[i + 1], 400 - row[i + 1]);
                row[i] -= moved;
                row[i + 1] += moved;
            }
        }
        assertEquals(400, row[0] + row[1] + row[2] + row[3]);
        assertTrue(row[3] >= 90, "the far end gets its share: " + java.util.Arrays.toString(row));
    }
}
