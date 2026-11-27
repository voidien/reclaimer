package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class LostShellLogTest {
    private static final UUID PLAYER = new UUID(1, 1);
    private static final UUID OTHER = new UUID(1, 2);
    private static final UUID SHELL = new UUID(2, 1);
    private static final UUID SECOND = new UUID(2, 2);

    @Test
    void aShellThatCannotWakeIsLoggedOnceHoweverOftenItDies() {
        LostShellLog log = new LostShellLog();
        assertTrue(log.first(PLAYER, SHELL), "the first failed wake is logged");
        for (int tick = 0; tick < 200; tick++) {
            assertFalse(log.first(PLAYER, SHELL), "the same shell was logged again on tick " + tick);
        }
    }

    @Test
    void anotherShellOrAnotherPlayerIsNews() {
        LostShellLog log = new LostShellLog();
        log.first(PLAYER, SHELL);
        assertTrue(log.first(PLAYER, SECOND), "a second shell is logged");
        assertTrue(log.first(OTHER, SECOND), "another player's is logged");
        assertFalse(log.first(OTHER, SECOND));
    }

    @Test
    void aPlayerWhoWokeIsLoggedAgainTheNextTime() {
        LostShellLog log = new LostShellLog();
        log.first(PLAYER, SHELL);
        log.forget(PLAYER);
        assertTrue(log.first(PLAYER, SHELL), "after a wake the same shell lost again is logged");
        log.clear();
        assertTrue(log.first(PLAYER, SHELL));
    }
}
