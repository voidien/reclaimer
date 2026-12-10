package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The names cache's timing: when a place is asked for again, which answers it takes and how much it holds. */
class ClientBlockNamesTest {
    private static final BlockPos AT = new BlockPos(3, 70, -9);

    @Test
    void anAskWaitsForItsAnswerThenTheAnswerIsKeptForAWhile() {
        ClientBlockNames.Cache cache = new ClientBlockNames.Cache();
        assertTrue(cache.shouldAsk(AT, 0));
        cache.asked(AT, 0);
        assertFalse(cache.shouldAsk(AT, ClientBlockNames.RESEND_MILLIS - 1), "asked again before the resend");
        assertTrue(cache.shouldAsk(AT, ClientBlockNames.RESEND_MILLIS), "an unanswered ask was never sent again");
        cache.answered(AT, Optional.of("Ore locker"), 100);
        assertEquals(Optional.of("Ore locker"), cache.known(AT, 100));
        assertFalse(cache.shouldAsk(AT, 100 + ClientBlockNames.KEEP_MILLIS - 1), "asked again while the answer was fresh");
        assertTrue(cache.shouldAsk(AT, 100 + ClientBlockNames.KEEP_MILLIS), "an old answer was never asked for again");
        cache.asked(AT, 100 + ClientBlockNames.KEEP_MILLIS);
        assertEquals(Optional.of("Ore locker"), cache.known(AT, 100 + ClientBlockNames.KEEP_MILLIS + 1), "the old name went while asking again");
        assertEquals(Optional.empty(), cache.known(AT, 100 + 2 * ClientBlockNames.KEEP_MILLIS), "a name far past its keep was still shown");
    }

    @Test
    void anAnswerNotAskedForIsDroppedAndTheCacheIsCapped() {
        ClientBlockNames.Cache cache = new ClientBlockNames.Cache();
        cache.answered(AT, Optional.of("Stray"), 0);
        assertEquals(Optional.empty(), cache.known(AT, 0));
        assertEquals(0, cache.size());
        for (int i = 0; i <= ClientBlockNames.MOST; i++) {
            cache.asked(new BlockPos(i, 0, 0), i);
        }
        assertEquals(ClientBlockNames.MOST, cache.size());
        assertTrue(cache.shouldAsk(new BlockPos(0, 0, 0), ClientBlockNames.MOST + 1), "the oldest place was not the one let go");
        assertFalse(cache.shouldAsk(new BlockPos(ClientBlockNames.MOST, 0, 0), ClientBlockNames.MOST + 1));
        cache.clear();
        assertEquals(0, cache.size());
    }
}
