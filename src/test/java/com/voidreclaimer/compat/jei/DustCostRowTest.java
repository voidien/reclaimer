package com.voidreclaimer.compat.jei;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Which dust cost in a JEI recipe the mouse is on, for its tooltip: the Replicator's and the Fabricator's categories share it. */
class DustCostRowTest {
    /** Every number 6 pixels wide, so a cost is its 9-pixel icon, a pixel, then the number: 16 pixels from its start. */
    private static int at(double x, double y, int count) {
        return DustCostRow.costAt(x, y, count, index -> 6);
    }

    @Test
    void theIconAndItsNumberAnswer() {
        assertEquals(0, at(0, 5, 2));
        assertEquals(0, at(15, 5, 2));
        assertEquals(1, at(DustCostRow.STEP, 5, 2));
        assertEquals(1, at(DustCostRow.STEP + 15, 5, 2));
    }

    @Test
    void theGapBeforeTheNextCostDoesNot() {
        assertEquals(-1, at(16, 5, 2));
        assertEquals(-1, at(DustCostRow.STEP - 1, 5, 2));
    }

    @Test
    void pastTheLastCostOrOffTheRowNothingAnswers() {
        assertEquals(-1, at(2 * DustCostRow.STEP + 1, 5, 2));
        assertEquals(-1, at(1, 5, 0));
        assertEquals(-1, at(-1, 5, 2));
        assertEquals(-1, at(1, DustCostRow.Y - 3, 2));
        assertEquals(0, at(1, DustCostRow.Y - 2, 2));
        assertEquals(0, at(1, DustCostRow.Y + 9, 2));
        assertEquals(-1, at(1, DustCostRow.Y + 10, 2));
    }
}
