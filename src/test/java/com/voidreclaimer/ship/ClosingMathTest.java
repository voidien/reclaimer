package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClosingMathTest {
    @Test
    void aVesselLooksTenSecondsAheadUpTo640Blocks() {
        assertEquals(200.0, ClosingMath.reach(20), 1e-9);
        assertEquals(640.0, ClosingMath.reach(100), 1e-9);
        assertEquals(0.0, ClosingMath.reach(-3), 1e-9);
    }

    @Test
    void secondsToImpactAreTheGapOverTheSpeed() {
        assertEquals(0.5, ClosingMath.secondsTo(20, 40), 1e-9);
        assertEquals(0.0, ClosingMath.secondsTo(-1, 40), 1e-9);
        assertEquals(Double.POSITIVE_INFINITY, ClosingMath.secondsTo(20, 0), 1e-9);
    }

    @Test
    void itWarnsOnlyWhenClosingFasterThanTheBreakSpeedAndWithinTheLook() {
        assertTrue(ClosingMath.warns(30, 20, 4));
        assertFalse(ClosingMath.warns(20, 20, 4), "at the break speed nothing breaks");
        assertFalse(ClosingMath.warns(15, 20, 4));
        assertFalse(ClosingMath.warns(30, 20, 10.5));
        assertTrue(ClosingMath.warns(30, 20, 10));
    }

    @Test
    void theAlarmSoundsUnderThreeSecondsEveryHalfSecond() {
        assertTrue(ClosingMath.alarms(2.99));
        assertTrue(ClosingMath.alarms(0));
        assertFalse(ClosingMath.alarms(3.0));
        assertFalse(ClosingMath.alarms(-1), "the clear word never alarms");
        assertTrue(ClosingMath.beeps(0));
        assertFalse(ClosingMath.beeps(5));
        assertTrue(ClosingMath.beeps(10));
    }
}
