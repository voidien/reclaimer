package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The status strip in a narrow panel: the word comes first, the percent gives way, and the word's room grows by the percent's. */
class StatusStripTest {
    @Test
    void thePercentShowsOnlyWithAGapAfterTheWord() {
        assertTrue(StatusStrip.showsPercent(100, 100 + StatusStrip.GAP));
        assertFalse(StatusStrip.showsPercent(100, 100 + StatusStrip.GAP - 1));
    }

    @Test
    void theWordsRoomEndsAGapBeforeWhatIsRightOfIt() {
        assertEquals(136 - StatusStrip.GAP - 19, StatusStrip.wordRoom(19, 136));
        assertTrue(StatusStrip.wordRoom(19, 136) > StatusStrip.wordRoom(19, 109), "without the percent the word has more room");
    }
}
