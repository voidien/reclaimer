package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PinnedObjectiveLayoutTest {
    /** The dust meter's last row for the four built-in kinds: 4 px from the top, 11 px a row. */
    private static final int FOUR_KINDS = 4 + 4 * 11;

    @Test
    void itSitsUnderTheDustMeter() {
        assertTrue(PinnedObjectiveLayout.y(FOUR_KINDS, 0, 320) > FOUR_KINDS);
    }

    @Test
    void itStaysBelowTheLinesCentredAtTheTop() {
        // With no meter (off deep space with no dust) or a short one (a pack with fewer kinds), it still sits clear of the top.
        assertTrue(PinnedObjectiveLayout.y(0, 0, 320) >= PinnedObjectiveLayout.CLEAR_OF_TOP);
        assertTrue(PinnedObjectiveLayout.y(4 + 2 * 11, 0, 320) >= PinnedObjectiveLayout.CLEAR_OF_TOP);
    }

    @Test
    void itGoesUnderTheTopCentreWhereTheyWouldMeet() {
        // A storm warning 120 px wide under the sensor's lines ends at 51; on the smallest GUI it starts at x 100, over the objective's 4 to 154.
        assertTrue(PinnedObjectiveLayout.y(0, 51, 100) > 51);
        assertTrue(PinnedObjectiveLayout.y(FOUR_KINDS, 70, 100) > 70);
    }

    @Test
    void itHoldsStillWhereTheyWouldNot() {
        // The same lines on a 960 wide GUI start at x 420: the objective stays where it was.
        assertEquals(PinnedObjectiveLayout.y(0, 0, 960), PinnedObjectiveLayout.y(0, 51, 420));
    }

    @Test
    void itClearsTheCrosshairOnTheShortestScreen() {
        // The shortest GUI is 240 px tall; the crosshair is 15 px across at its middle.
        assertTrue(PinnedObjectiveLayout.y(FOUR_KINDS, 0, 320) + PinnedObjectiveLayout.HEIGHT < 240 / 2 - 8);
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
