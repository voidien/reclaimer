package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PilotHudLayerTest {
    @Test
    void aSupplyRunsLowUnderItsShare() {
        assertTrue(PilotHudLayer.runningLow(3000, 16000, 0.25));
        assertFalse(PilotHudLayer.runningLow(4000, 16000, 0.25), "a quarter is not under a quarter");
        assertFalse(PilotHudLayer.runningLow(16000, 16000, 0.25));
    }

    @Test
    void aDrySupplyIsNotLowItIsGone() {
        assertFalse(PilotHudLayer.runningLow(0, 16000, 0.25));
    }

    @Test
    void aShareOfNothingNeverWarns() {
        assertFalse(PilotHudLayer.runningLow(1, 16000, 0.0));
    }

    @Test
    void anAxisRowWiderThanItsRoomWrapsIntoTwo() {
        // "RR RL NU ND YL YR" is 87 px; right of the hotbar on the smallest GUI there are 62.
        assertEquals(3, PilotHudLayer.upperLabels(87, 6, 62), "the first three go on a row over the rest");
        assertEquals(0, PilotHudLayer.upperLabels(51, 6, 62), "a row that fits stays one");
        assertEquals(0, PilotHudLayer.upperLabels(62, 6, 62), "exactly the room still fits");
    }
}
