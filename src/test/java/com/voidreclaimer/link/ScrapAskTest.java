package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Which click is the second one that scraps a parked body ({@link ScrapAsk}). */
class ScrapAskTest {
    private static final UUID BODY = new UUID(1L, 2L);
    private static final UUID OTHER = new UUID(1L, 3L);

    @Test
    void onlyTheSameBodyInTimeIsConfirmed() {
        ScrapAsk ask = new ScrapAsk(BODY, 100L);
        assertTrue(ask.confirmedBy(BODY, 100L + ScrapAsk.WINDOW_TICKS));
        assertFalse(ask.confirmedBy(BODY, 101L + ScrapAsk.WINDOW_TICKS), "too late");
        assertFalse(ask.confirmedBy(OTHER, 101L), "another body");
        assertFalse(ask.confirmedBy(BODY, 99L), "asked later than the click, by another world's clock");
    }

    @Test
    void nothingAskedConfirmsNothing() {
        assertFalse(ScrapAsk.NONE.confirmedBy(BODY, 0L));
    }
}
