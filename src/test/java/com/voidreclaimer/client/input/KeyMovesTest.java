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
    @Test
    void eachMoveHasItsOwnLineInTheOrderMade() {
        List<String> ids = KeyMoves.MOVES.stream().map(KeyMoves.Move::id).toList();
        assertEquals(List.of(WHEEL, KeyMoves.PROSPECTOR_OFF_K), ids, "a new move goes at the end, and no line is reused");
        assertEquals(ids.size(), Set.copyOf(ids).size());
    }

    @Test
    void theProspectorLeavesASavedPlainKOnly() {
        KeyMoves.Move prospector = KeyMoves.MOVES.get(1);
        assertEquals(org.lwjgl.glfw.GLFW.GLFW_KEY_K, prospector.oldKey(), "the terminal took K");
        assertTrue(KeyMoves.due(KeyMoves.done(List.of(WHEEL)), prospector.id(), true, false), "the wheel's line does not stop it");
        assertFalse(KeyMoves.due(Set.of(), prospector.id(), true, true), "Shift+K, the new default, is not moved again");
        assertFalse(KeyMoves.due(KeyMoves.done(List.of(prospector.id())), prospector.id(), true, false),
                "a player who put it back on K after the move keeps it");
    }
}
