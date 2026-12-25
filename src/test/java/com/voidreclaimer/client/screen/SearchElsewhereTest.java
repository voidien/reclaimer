package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The "N more in <category>" lines under the Replicator's list (row n1123n-search-all-tabs). */
class SearchElsewhereTest {
    private static final int ROW = 22;
    private static final int ROWS = 5;

    @Test
    void eachOtherCategoryWithAMatchGetsALineAndTheOpenOneGetsNone() {
        List<SearchElsewhere.Line> lines = SearchElsewhere.lines(0, ROW, ROWS, new int[] {3, 0, 1, 2}, 0, 1);
        assertEquals(List.of(new SearchElsewhere.Line(2, 1, 17), new SearchElsewhere.Line(3, 2, 17 + SearchElsewhere.STEP)), lines);
    }

    /** "No known design here matches." is wrapped to the list's width: the lines start below its last line, and none covers it. */
    @Test
    void underASentenceOfTwoLinesTheyStartLower() {
        List<SearchElsewhere.Line> lines = SearchElsewhere.lines(0, ROW, ROWS, new int[] {0, 1}, 0, 2);
        assertEquals(List.of(new SearchElsewhere.Line(1, 1, 26)), lines);
        assertTrue(lines.get(0).y() >= SearchElsewhere.NO_MATCH_TOP + 2 * SearchElsewhere.LINE, "it is drawn over the sentence's second line");
    }

    @Test
    void underShownRowsTheLinesStartBelowTheLastRow() {
        List<SearchElsewhere.Line> lines = SearchElsewhere.lines(2, ROW, ROWS, new int[] {2, 1}, 0, 1);
        assertEquals(List.of(new SearchElsewhere.Line(1, 1, 2 * ROW + SearchElsewhere.UNDER_ROWS)), lines);
    }

    @Test
    void aLineWithNoRoomInTheBoxIsLeftOut() {
        assertEquals(List.of(), SearchElsewhere.lines(ROWS, ROW, ROWS, new int[] {9, 1, 1}, 0, 1), "a full list still had lines under it");
        // Four rows leave 22 px: one line from 91 to 100 and one from 102 to 111 would pass the box's 110.
        List<SearchElsewhere.Line> lines = SearchElsewhere.lines(4, ROW, ROWS, new int[] {4, 1, 1, 1}, 0, 1);
        assertEquals(List.of(new SearchElsewhere.Line(1, 1, 4 * ROW + SearchElsewhere.UNDER_ROWS)), lines);
    }

    @Test
    void nothingFoundElsewhereIsNoLine() {
        assertEquals(List.of(), SearchElsewhere.lines(0, ROW, ROWS, new int[] {0, 0, 0}, 1, 1));
    }

    @Test
    void aClickReachesTheLineItIsOnAndNoFurtherThanItsWords() {
        List<SearchElsewhere.Line> lines = SearchElsewhere.lines(0, ROW, ROWS, new int[] {0, 1, 1}, 0, 1);
        int[] widths = {60, 80};
        assertSame(lines.get(0), SearchElsewhere.at(lines, widths, 0, lines.get(0).y()));
        assertSame(lines.get(1), SearchElsewhere.at(lines, widths, 79, lines.get(1).y() + SearchElsewhere.LINE));
        assertNull(SearchElsewhere.at(lines, widths, 60, lines.get(0).y()), "a click right of the first line's words reached it");
        assertNull(SearchElsewhere.at(lines, widths, 10, lines.get(0).y() - 1), "a click above the first line reached it");
        assertNull(SearchElsewhere.at(lines, widths, -1, lines.get(0).y()), "a click left of the lines reached one");
        assertNull(SearchElsewhere.at(lines, widths, 10, lines.get(1).y() + SearchElsewhere.LINE + 1), "a click below the last line reached it");
    }
}
