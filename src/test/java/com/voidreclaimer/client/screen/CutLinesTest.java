package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CutLinesTest {
    @Test
    void aTextThatFitsIsShownWholeAndNotCut() {
        assertEquals(new CutLines(2, false), CutLines.of(2, 3));
        assertEquals(new CutLines(3, false), CutLines.of(3, 3));
        assertEquals(new CutLines(0, false), CutLines.of(0, 3));
    }

    @Test
    void aLongerTextFillsTheRoomAndItsLastLineIsCut() {
        assertEquals(new CutLines(3, true), CutLines.of(7, 3));
        assertEquals(new CutLines(1, true), CutLines.of(2, 1));
    }

    @Test
    void noRoomShowsNothingAndSaysTheTextWasCut() {
        assertEquals(new CutLines(0, true), CutLines.of(4, 0));
        assertEquals(new CutLines(0, true), CutLines.of(4, -1), "a box whose lines went to other text");
    }
}
