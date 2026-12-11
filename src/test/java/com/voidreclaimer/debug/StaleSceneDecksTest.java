package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Which ship that joins a level is an orbit scene's old deck ({@link StaleSceneDecks#staleFor}). */
class StaleSceneDecksTest {
    private static final UUID NEW = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OLD = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void aDeckOfTheSceneNotInItsLatestBuildIsOld() {
        Map<String, Set<UUID>> latest = Map.of(OrbitScene.LAUNCH_PREFIX, Set.of(NEW));
        assertEquals(OrbitScene.LAUNCH_PREFIX, StaleSceneDecks.staleFor(latest, "Launch Test 64", OLD));
    }

    @Test
    void theLatestDecksAndOtherShipsAreKept() {
        Map<String, Set<UUID>> latest = Map.of(OrbitScene.LAUNCH_PREFIX, Set.of(NEW), OrbitScene.PREFIX, Set.of());
        assertNull(StaleSceneDecks.staleFor(latest, "Launch Test 64", NEW), "the deck just built");
        assertNull(StaleSceneDecks.staleFor(latest, "Station Alpha", OLD), "a ship of no scene");
        assertNull(StaleSceneDecks.staleFor(latest, null, OLD), "a ship with no name");
        // "Hole Orbit Test 28" does not start with "Orbit Test ": a scene not built since the server started keeps its decks.
        assertNull(StaleSceneDecks.staleFor(latest, "Hole Orbit Test 28", OLD), "a deck of a scene not built yet");
        assertNull(StaleSceneDecks.staleFor(Map.of(), "Launch Test 64", OLD), "nothing built yet");
    }
}
