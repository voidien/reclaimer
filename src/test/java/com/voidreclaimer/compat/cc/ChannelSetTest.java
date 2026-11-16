package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChannelSetTest {
    @Test
    void aChannelIsZeroToSixtyFiveFiveThirtyFive() {
        assertTrue(ChannelSet.valid(0));
        assertTrue(ChannelSet.valid(65_535));
        assertFalse(ChannelSet.valid(-1));
        assertFalse(ChannelSet.valid(65_536));
        ChannelSet set = new ChannelSet();
        assertThrows(IllegalArgumentException.class, () -> set.open(65_536));
        assertThrows(IllegalArgumentException.class, () -> set.open(-1));
        assertTrue(set.isEmpty(), "a refused channel was opened");
    }

    @Test
    void anOpenChannelIsOpenUntilClosedAndOpeningItAgainChangesNothing() {
        ChannelSet set = new ChannelSet();
        set.open(5);
        set.open(5);
        assertTrue(set.isOpen(5));
        assertFalse(set.isOpen(6));
        assertEquals(1, set.size());
        set.close(5);
        assertFalse(set.isOpen(5));
        set.close(5);
        assertTrue(set.isEmpty());
    }

    @Test
    void aHundredAndTwentyEightOpenIsTheMostAndAClosedChannelMakesRoom() {
        ChannelSet set = new ChannelSet();
        for (int channel = 0; channel < ChannelSet.MAX_OPEN; channel++) {
            set.open(channel);
        }
        set.open(7);
        assertEquals(128, set.size(), "a channel opened twice was counted twice");
        IllegalStateException full = assertThrows(IllegalStateException.class, () -> set.open(500));
        assertEquals("Too many open channels", full.getMessage());
        assertFalse(set.isOpen(500));
        set.close(0);
        set.open(500);
        assertTrue(set.isOpen(500));
        set.closeAll();
        assertTrue(set.isEmpty());
        assertFalse(set.isOpen(7));
    }
}
