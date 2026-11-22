package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.PlayerCache;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** {@link PlayerCachesReadout}: each cache by name with the players it holds, and the ones held for a player who has gone. */
class PlayerCachesReadoutTest {
    private static final UUID A = UUID.fromString("6f1c2a5e-0000-4000-8000-0000000000a1");
    private static final UUID B = UUID.fromString("6f1c2a5e-0000-4000-8000-0000000000b1");

    @Test
    void noCachesSaysSo() {
        assertEquals(List.of("No sender has made a player cache yet."), PlayerCachesReadout.lines(List.of(), Set.of(A)));
    }

    @Test
    void eachCacheIsOneLineWithItsNameAndHowManyPlayers() {
        List<String> lines = PlayerCachesReadout.lines(
                List.of(new PlayerCache.Row("gravity fields", Set.of(A, B)), new PlayerCache.Row("spin", Set.of(A))), Set.of(A, B));
        assertEquals(3, lines.size());
        assertEquals("2 player caches, 2 online; none holds a player who has left.", lines.get(0));
        assertEquals("  gravity fields: 2 players", lines.get(1));
        assertEquals("  spin: 1 player", lines.get(2));
    }

    @Test
    void aCacheHoldingAPlayerWhoHasLeftIsNamedAndCounted() {
        List<String> lines = PlayerCachesReadout.lines(
                List.of(new PlayerCache.Row("gravity fields", Set.of(A)), new PlayerCache.Row("spin", Set.of(A, B))), Set.of(A));
        assertTrue(lines.get(0).contains("1 entry for a player who has left"), lines.get(0));
        assertEquals("  gravity fields: 1 player", lines.get(1), "a cache with nobody gone says nothing of it");
        assertEquals("  spin: 2 players, 1 not online", lines.get(2));
    }

    @Test
    void severalEntriesForPlayersWhoHaveLeftArePluralInTheFirstLine() {
        List<String> lines = PlayerCachesReadout.lines(
                List.of(new PlayerCache.Row("gravity fields", Set.of(A, B)), new PlayerCache.Row("spin", Set.of(A, B))), Set.of());
        assertTrue(lines.get(0).contains("4 entries for a player who has left"), lines.get(0));
    }

    @Test
    void aCacheMadeWithANameAppearsInTheRowsWithItsPlayers() {
        PlayerCache<String> cache = PlayerCache.create("readout test cache");
        cache.put(A, "told");
        PlayerCache.Row row = PlayerCache.rows().stream().filter(r -> r.name().equals("readout test cache")).findFirst().orElseThrow();
        assertEquals(Set.of(A), row.players());
        cache.put(B, "told");
        assertEquals(Set.of(A), row.players(), "a row is a copy: later puts do not change it");
    }
}
