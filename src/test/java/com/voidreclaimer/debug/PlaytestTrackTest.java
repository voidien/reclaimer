package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PlaytestTrackTest {
    @Test
    void aLineComesWhenTrackingStartsEndsOrChangesShip() {
        assertTrue(PlaytestFormat.trackChanged("", "a"));
        assertTrue(PlaytestFormat.trackChanged("a", ""));
        assertTrue(PlaytestFormat.trackChanged("a", "b"));
        assertFalse(PlaytestFormat.trackChanged("a", "a"));
        assertFalse(PlaytestFormat.trackChanged("", ""));
    }

    @Test
    void theFirstSightIsALineOnlyOnAShip() {
        assertTrue(PlaytestFormat.trackChanged(null, "a"));
        assertFalse(PlaytestFormat.trackChanged(null, ""));
    }
}
