package com.voidreclaimer.client.sound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LaunchRumbleTest {
    @Test
    void aStillPadThatNeverFiredIsSilent() {
        assertEquals(0f, LaunchRumble.strength(false, 0f, -1));
        assertEquals(0f, LaunchRumble.strength(false, 0.7f, -1), "a wind-up left part-way by a stopped shaft");
        assertEquals(0f, LaunchRumble.strength(false, 0f, LaunchRumble.BURST_TICKS), "a launch long gone");
    }

    @Test
    void aWindUpRumblesHarderAsItBuilds() {
        float start = LaunchRumble.strength(true, 0f, -1);
        float half = LaunchRumble.strength(true, 0.5f, -1);
        float full = LaunchRumble.strength(true, 1f, -1);
        assertEquals(LaunchRumble.WINDING_LEAST, start, 1e-6f, "a wind-up starts at its least");
        assertTrue(start < half && half < full, start + " < " + half + " < " + full);
        assertEquals(1f, full, 1e-6f, "full at the shot");
        assertEquals(1f, LaunchRumble.strength(true, 3f, -1), 1e-6f, "kept within 0 to 1");
    }

    @Test
    void aLaunchShakesThePadAndFades() {
        assertEquals(1f, LaunchRumble.strength(false, 0f, 0), 1e-6f, "the shot itself");
        float soon = LaunchRumble.strength(false, 0f, 5);
        float later = LaunchRumble.strength(false, 0f, LaunchRumble.BURST_TICKS - 5);
        assertTrue(soon > later && later > 0f, soon + " > " + later + " > 0");
        assertEquals(LaunchRumble.WINDING_LEAST, LaunchRumble.strength(true, 0f, LaunchRumble.BURST_TICKS - 1), 0.01f,
                "the next wind-up's rumble carries on as the shake dies away");
    }
}
