package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BoxOverlayWalkerLineTest {
    @Test
    void standingWalkerHasItsArmsOff() {
        assertEquals("  walker: on the ground, landed, not engaged, arms off (on the ground), trunk blue", BoxOverlay.walkerLine(true, true, false, false));
    }

    @Test
    void flyingWalkerHasItsArmsOn() {
        assertEquals("  walker: off the ground, not landed, engaged, arms on, trunk blue", BoxOverlay.walkerLine(false, false, true, false));
    }

    @Test
    void heldWalkerOffTheGroundHasItsArmsOff() {
        // Resting on a wall a frame's field pulls it toward: landed, but not on vanilla's ground.
        assertEquals("  walker: off the ground, landed, not engaged, arms off (held in a frame), trunk blue", BoxOverlay.walkerLine(false, true, false, true));
    }

    @Test
    void aBodyNoPlayerFliesHasNoPilot() {
        assertEquals("  walker: off the ground, not landed, no pilot, arms on, trunk blue", BoxOverlay.walkerLine(false, false, null, false));
    }
}
