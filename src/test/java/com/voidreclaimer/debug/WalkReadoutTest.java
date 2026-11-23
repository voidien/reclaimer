package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The words of the walk readout's two lines (idea n1120z-debug-walk). */
class WalkReadoutTest {
    @Test
    void theServerLineGivesTheStepThePaceAndTheSpeedWithoutIt() {
        assertEquals("Walk: void_reclaimer:colossus, step 1.25 blocks (0.60 without its size class), pace x1.50, walking speed 0.1500 (0.1000 without the pace)",
                WalkReadout.line("void_reclaimer:colossus", 1.25, 0.6, 1.5, 0.15));
    }

    @Test
    void aBodyWithNoPaceWalksAtItsOwnSpeed() {
        assertEquals("Walk: void_reclaimer:mech, step 0.60 blocks (0.60 without its size class), pace x1.00, walking speed 0.1000 (0.1000 without the pace)",
                WalkReadout.line("void_reclaimer:mech", 0.6, 0.6, 1.0, 0.1));
    }

    @Test
    void theViewLineGivesTheWidthBeforeAndAfterThePaceCameOff() {
        assertEquals("Client: view width x1.000 (x1.250 before the pace x1.50 came off; FOV Effects 100%)", WalkReadout.viewLine(1.25f, 1f, 1.5f, 1.0));
        assertEquals("Client: view width x1.075 (x1.200 before the pace x1.50 came off; FOV Effects 50%)", WalkReadout.viewLine(1.2f, 1.075f, 1.5f, 0.5));
    }

    @Test
    void withNoPaceTheViewLineSaysSo() {
        assertEquals("Client: view width: no pace to take off", WalkReadout.viewLine(1.1f, 1.1f, 1f, 1.0));
    }
}
