package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CutLinesTest {
    @Test
    void theLineSayingWhatABlockIsTakesWhatItNeedsAndTheDescriptionShowsOnlyInTwoLinesOrMore() {
        assertEquals(new CutLines.Share(4, 0), CutLines.share(5, 4, 4), "five lines: one left is a stub that says the same words, so none");
        assertEquals(new CutLines.Share(2, 3), CutLines.share(5, 2, 4), "a short line leaves the description three");
        assertEquals(new CutLines.Share(3, 0), CutLines.share(3, 4, 2), "a recipe that takes items: the line fills the box");
        assertEquals(new CutLines.Share(2, 0), CutLines.share(2, 4, 4), "a price note took a line: two left, both the line's");
        assertEquals(new CutLines.Share(2, 2), CutLines.share(6, 2, 2));
    }

    @Test
    void theDescriptionKeepsTheRoomWhenOnlyOneLineIsLeftOfTheBox() {
        assertEquals(new CutLines.Share(0, 1), CutLines.share(1, 4, 4), "one line of room: the description keeps it, as before the first existed");
        assertEquals(new CutLines.Share(0, 0), CutLines.share(0, 4, 4));
        assertEquals(new CutLines.Share(0, 0), CutLines.share(-1, 4, 4), "a box whose lines went to other text");
    }

    @Test
    void withNoDescriptionTheFirstTakesWhatItNeedsOfTheRoom() {
        assertEquals(new CutLines.Share(4, 0), CutLines.share(5, 4, 0));
        assertEquals(new CutLines.Share(5, 0), CutLines.share(5, 9, 0));
        assertEquals(new CutLines.Share(1, 0), CutLines.share(1, 4, 0));
        assertEquals(new CutLines.Share(0, 0), CutLines.share(0, 4, 0));
    }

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

    /** Every character six pixels wide, as a plain font. */
    private static int six(String text) {
        return text.length() * 6;
    }

    @Test
    void aLineThatFitsThePixelRoomIsDrawnWhole() {
        assertEquals("Needs 6 more Metallic.", CutLines.fit(CutLinesTest::six, "Needs 6 more Metallic.", 200));
        assertEquals("abc", CutLines.fit(CutLinesTest::six, "abc", 18), "exactly the room fits");
    }

    @Test
    void aLongerLineIsItsLongestStartThatFitsWithDotsAfterIt() {
        String line = "Needs room for 10 Metallic; you can hold 5. Storage Pods and Dust Compressors add room.";
        String cut = CutLines.fit(CutLinesTest::six, line, 200);
        assertEquals("Needs room for 10 Metallic; yo...", cut, "thirty characters and the dots: 198 of the 200 pixels, one more would be 204");
        assertTrue(six(cut) <= 200, "the cut line fits the room");
    }

    @Test
    void theSpacesBeforeTheDotsAreDropped() {
        assertEquals("ab...", CutLines.fit(CutLinesTest::six, "ab cdefgh", 36), "\"ab ...\" would fit 36 pixels, but a space before the dots is not kept");
    }

    @Test
    void aLineJustOverTheRoomLosesOnlyWhatItMust() {
        assertEquals("abcdef...", CutLines.fit(CutLinesTest::six, "abcdefghij", 59), "ten characters are 60 pixels; the most 59 holds is six and the dots, not half the line");
    }

    @Test
    void aRoomTooSmallForTheDotsGivesNothing() {
        assertEquals("", CutLines.fit(CutLinesTest::six, "abcdef", 17));
        assertEquals("...", CutLines.fit(CutLinesTest::six, "abcdef", 18));
    }
}
