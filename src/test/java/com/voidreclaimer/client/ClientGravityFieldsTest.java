package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Gravity sync PR 2: which client level flies by the server's list ({@link ClientGravityFields#goesBy}), and which by its own generators. */
class ClientGravityFieldsTest {
    @Test
    void onlyThePlayersOwnLevelInTheDimensionTheListCameForGoesByIt() {
        assertTrue(ClientGravityFields.goesBy(true, "deep_space", "deep_space"), "the player's level, the list's dimension");
        assertFalse(ClientGravityFields.goesBy(true, null, "deep_space"), "no list came yet: its own generators");
        assertFalse(ClientGravityFields.goesBy(true, "deep_space", "ruined_earth"), "a list for the dimension it left");
        assertFalse(ClientGravityFields.goesBy(false, "deep_space", "deep_space"), "another level, Ponder's or a render world");
    }

    /** {@code /vrclient statics} tells no list from an empty one (the owner's idea n1119f-statics-no-list). */
    @Test
    void staticsSaysWhenNoListCameForHere() {
        assertEquals("no list yet", ClientGravityFields.waiting(null, "deep_space"));
        assertEquals("no list yet", ClientGravityFields.waiting(null, null));
        assertNull(ClientGravityFields.waiting("deep_space", "deep_space"), "a list for here: its count is read");
        assertEquals("no list yet for this dimension (the last was for deep_space)", ClientGravityFields.waiting("deep_space", "ruined_earth"));
        assertNull(ClientGravityFields.waiting("deep_space", null), "outside a world: its count is read");
    }
}
