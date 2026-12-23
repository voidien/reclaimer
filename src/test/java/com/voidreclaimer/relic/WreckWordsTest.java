package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The one line taken from a wreck's text: a log's first sentence, or a signal whole. */
class WreckWordsTest {
    @Test
    void aLogGivesItsFirstSentence() {
        assertEquals("Day one.", WreckWords.shown("Day one. The drills hold.", false));
        assertEquals("Who asked?", WreckWords.shown("Who asked?\nNobody did.", false));
        assertEquals("Mass 0.15 and falling.", WreckWords.shown("Mass 0.15 and falling. Then none.", false));
        assertEquals("No end to it", WreckWords.shown("No end to it", false));
        assertEquals("Only one.", WreckWords.shown("Only one.", false));
        assertEquals("", WreckWords.shown("", false));
    }

    @Test
    void aSignalIsHeardWhole() {
        String marked = "*To anyone* receiving: hold. *Take the seeds.*";
        assertEquals(marked.replace("*", ""), WreckWords.shown(marked, true));
    }
}
