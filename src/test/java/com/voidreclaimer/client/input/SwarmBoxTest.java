package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SwarmBoxTest {
    /** The box rode in the middle of the view through a whole flight (the replay of 2026-11-24): it shows only under 3 blocks a second. */
    @Test
    void theBoxInOpenSpaceShowsOnlyWhenSlow() {
        assertTrue(SwarmBox.shown(0.0, false, false), "at rest");
        assertTrue(SwarmBox.shown(2.9, false, false), "under 3 blocks a second");
        assertFalse(SwarmBox.shown(3.0, false, false), "at 3 blocks a second");
        assertFalse(SwarmBox.shown(10.0, false, false), "in flight");
    }

    /** Against a block's face, or aboard a ship (whose speed is in the body's), the box stays whatever the speed. */
    @Test
    void theBoxOnAFaceOrAboardStays() {
        assertTrue(SwarmBox.shown(10.0, true, false), "on a face");
        assertTrue(SwarmBox.shown(10.0, false, true), "aboard a ship");
    }
}
