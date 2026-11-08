package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RollSettleTest {
    @Test
    void aJumpIsTakenOffTheShortWayRound() {
        assertEquals(-90f, RollSettle.offset(0f, 90f), 1e-4);
        // From 170 to -170 is 20 degrees on, not 340 back.
        assertEquals(-20f, RollSettle.offset(170f, -170f), 1e-4);
        assertEquals(20f, RollSettle.offset(-170f, 170f), 1e-4);
    }

    @Test
    void itEasesAtTheCappedRateAndStopsAtZero() {
        float half = (float) (RollSettle.DEGREES_PER_SECOND * 0.05);
        assertEquals(90f - half, RollSettle.ease(90f, 0.05), 1e-4);
        assertEquals(-90f + half, RollSettle.ease(-90f, 0.05), 1e-4);
        assertEquals(0f, RollSettle.ease(1f, 0.05), 0f);
    }

    @Test
    void aStalledFrameDoesntSkipTheEase() {
        float most = (float) (RollSettle.DEGREES_PER_SECOND * RollSettle.LONGEST_FRAME);
        assertEquals(90f - most, RollSettle.ease(90f, 5.0), 1e-4);
    }

    @Test
    void aQuarterTurnTakesHalfASecond() {
        float offset = 90f;
        int frames = 0;
        while (offset != 0f) {
            offset = RollSettle.ease(offset, 1.0 / 60.0);
            frames++;
        }
        assertEquals(30, frames, 1);
    }

    @Test
    void aJumpInOneFrameIsTellableFromATurn() {
        assertFalse(RollSettle.jumped(10f, 14f), "a roll key's frame");
        assertFalse(RollSettle.jumped(178f, -178f), "across the seam");
        assertTrue(RollSettle.jumped(0f, 90f), "a hold onto another face");
        assertTrue(RollSettle.jumped(-30f, 30f), "a take-off's roll arriving");
    }
}
