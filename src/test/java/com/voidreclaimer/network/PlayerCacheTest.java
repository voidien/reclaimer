package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** {@link PlayerCache}: what a sender last told a player, forgotten when it logs out and emptied when the server stops. */
class PlayerCacheTest {
    private static final UUID A = UUID.fromString("6f1c2a5e-0000-4000-8000-00000000000a");
    private static final UUID B = UUID.fromString("6f1c2a5e-0000-4000-8000-00000000000b");

    @Test
    void whatAPlayerWasToldIsReadBackAndAnotherPlayerWasToldNothing() {
        PlayerCache<String> cache = PlayerCache.create("test");
        assertNull(cache.get(A), "nothing told yet");
        assertNull(cache.put(A, "first"), "nothing was told before");
        assertEquals("first", cache.put(A, "second"), "put gives what was told before");
        assertEquals("second", cache.get(A), "the last thing told");
        assertNull(cache.get(B), "another player");
        assertEquals(1, cache.size());
    }

    @Test
    void aPlayerWhoLogsOutIsForgottenInEveryCacheAndOnlyThatPlayer() {
        PlayerCache<String> fields = PlayerCache.create("test");
        PlayerCache<Integer> spins = PlayerCache.create("test");
        fields.put(A, "fields");
        fields.put(B, "fields");
        spins.put(A, 1);
        PlayerCache.forgetEverywhere(A);
        assertNull(fields.get(A), "the first sender told it again");
        assertNull(spins.get(A), "the second sender told it again");
        assertEquals("fields", fields.get(B), "a player who stayed is kept");
    }

    @Test
    void theServersStopEmptiesEveryCacheEvenOneMadeAfterAnother() {
        PlayerCache<String> early = PlayerCache.create("test");
        early.put(A, "told");
        PlayerCache<String> late = PlayerCache.create("test");
        late.put(B, "told");
        PlayerCache.clearEverything();
        assertEquals(0, early.size());
        assertEquals(0, late.size());
    }
}
