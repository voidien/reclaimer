package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** A saved key moves once, only from the old key and only with no modifier (the owner's answer of 2026-11-19, n1119j-wheel-alt). */
class KeyMovesTest {
    private static final String WHEEL = KeyMoves.WHEEL_OFF_LEFT_ALT;

    @Test
    void aSavedOldKeyMovesTheFirstTime() {
        assertTrue(KeyMoves.due(Set.of(), WHEEL, true, false));
    }

    @Test
    void aMoveDoneBeforeIsNotDoneAgain() {
        assertFalse(KeyMoves.due(KeyMoves.done(List.of(WHEEL)), WHEEL, true, false),
                "a player who put the wheel back on Left Alt after the move keeps it");
    }

    @Test
    void anotherKeyOrAModifierIsLeftAlone() {
        assertFalse(KeyMoves.due(Set.of(), WHEEL, false, false), "a key the player chose stays");
        assertFalse(KeyMoves.due(Set.of(), WHEEL, true, true), "Ctrl+Left Alt was chosen, not the old default");
    }

    @Test
    void theFileSkipsBlankLinesAndComments() {
        assertEquals(Set.of(WHEEL, "another_move"),
                KeyMoves.done(List.of("# moves done", "", "  " + WHEEL + "  ", "another_move", WHEEL)));
    }
}
