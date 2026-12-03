package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

/** A station chest's header counts the shown page's open slots and those holding something ({@link ChestPane}). */
class ChestPaneTest {
    @Test
    void aClosedSlotThatStillHoldsSomethingCountsInNeither() {
        // 20 open slots, the first ten full; slot 22 closed but holding a stack (a chest that shrank), as the Anchor's debug look has it.
        int[] count = ChestPane.count(index -> index < 20, index -> index < 10 || index == 22);
        assertArrayEquals(new int[] {20, 10}, count, "open, then used");
    }

    @Test
    void aFullPageCountsEverySlot() {
        assertArrayEquals(new int[] {27, 27}, ChestPane.count(index -> true, index -> true));
        assertArrayEquals(new int[] {5, 0}, ChestPane.count(index -> index < 5, index -> false), "a new Anchor's five empty slots");
    }
}
