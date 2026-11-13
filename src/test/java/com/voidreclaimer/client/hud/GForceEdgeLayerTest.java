package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The G-force edge's sizes and fade (G-force, step 4c). */
public class GForceEdgeLayerTest {
    @Test
    void theDepthIsASixteenthOfTheShorterSideWithinBounds() {
        assertEquals(15, GForceEdgeLayer.depth(320, 240));
        assertEquals(GForceEdgeLayer.SHALLOWEST, GForceEdgeLayer.depth(100, 60));
        assertEquals(GForceEdgeLayer.DEEPEST, GForceEdgeLayer.depth(1920, 1080));
    }

    @Test
    void lessFlashingHoldsItSteadyAtThePulsesLow() {
        for (float ticks : new float[] {0f, 5f, 10f, 13.3f}) {
            assertEquals(GForceEdgeLayer.PULSE_LOW, GForceEdgeLayer.pulse(true, ticks), 1e-6);
        }
    }

    @Test
    void itPulsesOnceASecondBetweenItsLowAndFull() {
        assertEquals(1f, GForceEdgeLayer.pulse(false, 0f), 1e-5);
        assertEquals(GForceEdgeLayer.PULSE_LOW, GForceEdgeLayer.pulse(false, GForceEdgeLayer.PULSE_TICKS / 2), 1e-5);
        assertEquals(1f, GForceEdgeLayer.pulse(false, GForceEdgeLayer.PULSE_TICKS), 1e-5);
        for (float ticks = 0f; ticks < 40f; ticks += 0.7f) {
            float pulse = GForceEdgeLayer.pulse(false, ticks);
            assertTrue(pulse >= GForceEdgeLayer.PULSE_LOW - 1e-6 && pulse <= 1f + 1e-6, "pulse " + pulse + " at " + ticks);
        }
    }

    @Test
    void itFadesInwardAndWithStrength() {
        int depth = 16;
        assertEquals(Math.round(255 * GForceEdgeLayer.MOST_ALPHA), GForceEdgeLayer.alpha(1.0, 1f, 0, depth), "the edge itself at full");
        assertEquals(0, GForceEdgeLayer.alpha(1.0, 1f, depth, depth), "nothing at its depth");
        int previous = Integer.MAX_VALUE;
        for (int inset = 0; inset < depth; inset++) {
            int alpha = GForceEdgeLayer.alpha(1.0, 1f, inset, depth);
            assertTrue(alpha <= previous, "fades inward");
            previous = alpha;
        }
        assertTrue(GForceEdgeLayer.alpha(0.35, 1f, 0, depth) < GForceEdgeLayer.alpha(1.0, 1f, 0, depth), "weaker at caution");
        assertTrue(GForceEdgeLayer.alpha(1.0, GForceEdgeLayer.PULSE_LOW, 0, depth) < GForceEdgeLayer.alpha(1.0, 1f, 0, depth), "dimmer at the pulse's low");
        assertEquals(0, GForceEdgeLayer.alpha(0.0, 1f, 0, depth));
    }
}
