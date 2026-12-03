package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** An empty slot's ghost: the tag's items take turns, a second each, from the first, and a tag with none shows nothing. */
class SlotGhostTest {
    @Test
    void theItemsTakeTurnsASecondEach() {
        assertEquals(0, SlotGhost.turn(3, 0));
        assertEquals(0, SlotGhost.turn(3, SlotGhost.TURN_MILLIS - 1));
        assertEquals(1, SlotGhost.turn(3, SlotGhost.TURN_MILLIS));
        assertEquals(2, SlotGhost.turn(3, 2 * SlotGhost.TURN_MILLIS));
        assertEquals(0, SlotGhost.turn(3, 3 * SlotGhost.TURN_MILLIS), "back to the first");
        assertEquals(0, SlotGhost.turn(3, SlotGhost.TURN_MILLIS / 2), "half a second in: still the first");
        assertEquals(1, SlotGhost.turn(4, SlotGhost.TURN_MILLIS * 3 / 2), "a second and a half in: the second");
        assertEquals(0, SlotGhost.turn(1, 12345), "one item always shows");
    }

    @Test
    void aTagWithNoItemsShowsNothing() {
        assertEquals(-1, SlotGhost.turn(0, 5000));
    }
}
