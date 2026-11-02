package com.voidreclaimer.client.hud;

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
}
