package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ObjectiveRowsTest {
    /** A hint that fits one line leaves the rows as they always were: 35 apart, a hint each, the bar 30 down. */
    @Test
    void aShortHintLeavesTheRowsAlone() {
        ObjectiveRows rows = ObjectiveRows.of(3, 1);
        for (int i = 0; i < 3; i++) {
            assertEquals(i * 35, rows.top(i));
            assertEquals(1, rows.hintLines(i));
            assertEquals(30, rows.bar(i));
        }
        assertEquals(103, rows.bottom());
    }

    /** A first hint of two lines or more is drawn on two; the rows under it move down a line, and the box ends where it did. */
    @Test
    void theFirstHintTakesTwoLinesAndTheBoxIsNoTaller() {
        for (int lines : new int[] {2, 3, 7}) {
            ObjectiveRows rows = ObjectiveRows.of(3, lines);
            assertEquals(2, rows.hintLines(0));
            assertEquals(40, rows.bar(0));
            assertEquals(45, rows.top(1));
            assertEquals(1, rows.hintLines(1));
            assertEquals(80, rows.top(2));
            assertEquals(0, rows.hintLines(2), "the last row gives up its hint line");
            assertEquals(20, rows.bar(2));
            assertEquals(ObjectiveRows.of(3, 1).bottom(), rows.bottom());
        }
    }

    /** With fewer than three objectives there is room, and every row keeps its hint. */
    @Test
    void twoObjectivesKeepBothHints() {
        ObjectiveRows rows = ObjectiveRows.of(2, 2);
        assertEquals(2, rows.hintLines(0));
        assertEquals(1, rows.hintLines(1));
        assertEquals(45, rows.top(1));
        assertEquals(ObjectiveRows.of(1, 2).hintLines(0), 2);
    }

    /** The wide Journal's roomy box: the last of three keeps its hint under a two-line first, and every row still fits the left zone. */
    @Test
    void aRoomyBoxKeepsTheLastHint() {
        ObjectiveRows rows = ObjectiveRows.of(3, 2, true);
        assertEquals(2, rows.hintLines(0));
        assertEquals(1, rows.hintLines(2), "the last keeps its hint line");
        assertEquals(30, rows.bar(2));
        JournalLayout wide = JournalLayout.twoZones();
        org.junit.jupiter.api.Assertions.assertTrue(rows.bottom() <= wide.objectivesBottom() - wide.objectivesTop(),
                "three objectives fit the wide Journal's left zone: " + rows.bottom());
    }
}
