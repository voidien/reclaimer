package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PinnedObjectiveLayoutTest {
    /** The dust meter's last row for the four built-in kinds: 4 px from the top, 11 px a row. */
    private static final int FOUR_KINDS = 4 + 4 * 11;

    @Test
    void itSitsUnderTheDustMeter() {
        assertTrue(PinnedObjectiveLayout.y(FOUR_KINDS) > FOUR_KINDS);
    }

    @Test
    void itStaysBelowTheLinesCentredAtTheTop() {
        // With no meter (off deep space with no dust) or a short one (a pack with fewer kinds), it still clears the weather line and the sensor panel.
        assertTrue(PinnedObjectiveLayout.y(0) >= PinnedObjectiveLayout.CLEAR_OF_TOP);
        assertTrue(PinnedObjectiveLayout.y(4 + 2 * 11) >= PinnedObjectiveLayout.CLEAR_OF_TOP);
    }

    @Test
    void itClearsTheCrosshairOnTheShortestScreen() {
        // The shortest GUI is 240 px tall; the crosshair is 15 px across at its middle.
        assertTrue(PinnedObjectiveLayout.y(FOUR_KINDS) + PinnedObjectiveLayout.HEIGHT < 240 / 2 - 8);
    }

    @Test
    void itStaysInTheLeftHalfOfTheNarrowestScreen() {
        assertTrue(PinnedObjectiveLayout.X + PinnedObjectiveLayout.WIDTH <= 320 / 2);
    }

    @Test
    void theBarFillsByShareAndNeverSpills() {
        assertEquals(0, PinnedObjectiveLayout.filled(0f));
        assertEquals(PinnedObjectiveLayout.WIDTH / 2, PinnedObjectiveLayout.filled(0.5f));
        assertEquals(PinnedObjectiveLayout.WIDTH, PinnedObjectiveLayout.filled(1.7f));
        assertEquals(0, PinnedObjectiveLayout.filled(-1f));
    }
}
