package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WatchingTest {
    @Test
    void aLinkedDroneFliesToItsPadWatchesThereAndHoldsWithThePadGone() {
        assertEquals(Watching.Phase.IDLE, Watching.after(false, true, true), "a drone with no watch link watched");
        assertEquals(Watching.Phase.TO_PAD, Watching.after(true, true, false));
        assertEquals(Watching.Phase.WATCHING, Watching.after(true, true, true));
        assertEquals(Watching.Phase.NO_PAD, Watching.after(true, false, true), "a drone watched from a pad that is gone");
        assertEquals(Watching.Phase.NO_PAD, Watching.after(true, false, false));
    }

    @Test
    void onlyTheFlightMovesAndOnlyAGonePadWaits() {
        for (Watching.Phase phase : Watching.Phase.values()) {
            assertEquals(phase == Watching.Phase.TO_PAD, Watching.moving(phase), phase + " moving");
            assertEquals(phase == Watching.Phase.NO_PAD, Watching.waiting(phase), phase + " waiting");
        }
        assertTrue(Watching.moving(Watching.Phase.TO_PAD));
        assertFalse(Watching.waiting(Watching.Phase.WATCHING), "watching at the pad is the drone's work, not a wait");
    }
}
