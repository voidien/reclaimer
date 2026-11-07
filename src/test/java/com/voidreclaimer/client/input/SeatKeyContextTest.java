package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.junit.jupiter.api.Test;

/** The Helm's keys and the body's are never active together, so they can share a key (docs/design/ui.md, "Keys"). */
class SeatKeyContextTest {
    @Test
    void theHelmsKeysWorkOnlyAtAHelm() {
        assertTrue(SeatKeyContext.active(true, false, true, true));
        assertFalse(SeatKeyContext.active(true, false, true, false), "away from a Helm");
        assertFalse(SeatKeyContext.active(true, true, true, true), "with a screen open");
    }

    @Test
    void theBodysKeysWorkOnlyAwayFromAHelm() {
        assertTrue(SeatKeyContext.active(false, false, true, false));
        assertFalse(SeatKeyContext.active(false, false, true, true), "at a Helm");
        assertFalse(SeatKeyContext.active(false, true, true, false), "with a screen open");
        assertFalse(SeatKeyContext.active(false, false, false, false), "out of a world");
    }

    @Test
    void theTwoNeverConflictButEachConflictsWithInGameKeys() {
        assertFalse(SeatKeyContext.HELM.conflicts(SeatKeyContext.BODY) || SeatKeyContext.BODY.conflicts(SeatKeyContext.HELM));
        assertTrue(SeatKeyContext.HELM.conflicts(SeatKeyContext.HELM));
        assertTrue(SeatKeyContext.HELM.conflicts(KeyConflictContext.IN_GAME), "a Helm key and an in-game key on one key both fire");
        assertTrue(SeatKeyContext.BODY.conflicts(KeyConflictContext.UNIVERSAL));
        assertFalse(SeatKeyContext.HELM.conflicts(KeyConflictContext.GUI), "no screen is open at the Helm");
    }
}
