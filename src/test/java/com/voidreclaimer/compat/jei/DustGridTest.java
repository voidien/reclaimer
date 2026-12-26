package com.voidreclaimer.compat.jei;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Where the dusts of a Recycler's JEI page stand, and what is written there. */
class DustGridTest {
    @Test
    void theMouseFindsEachPlaceThatHasADust() {
        for (int kinds = 1; kinds <= DustGrid.PLACES; kinds++) {
            for (int place = 0; place < DustGrid.PLACES; place++) {
                assertEquals(place < kinds ? place : -1, DustGrid.placeAt(DustGrid.x(place) + 1, DustGrid.y(place) + 1, kinds), "place " + place + " of " + kinds + " kinds");
            }
        }
        assertEquals(-1, DustGrid.placeAt(DustGrid.LEFT - 1, DustGrid.TOP, 6), "over the arrow");
        assertEquals(-1, DustGrid.placeAt(DustGrid.LEFT + 2 * DustGrid.COLUMN, DustGrid.TOP, 6), "off the right side");
        assertEquals(-1, DustGrid.placeAt(DustGrid.LEFT, DustGrid.y(5) + DustGrid.ROW, 6), "over the energy");
    }

    @Test
    void kindsThatDoNotFitShareTheLastPlace() {
        assertEquals(6, DustGrid.own(6));
        assertEquals(5, DustGrid.own(8));
        assertEquals(5, DustGrid.placeAt(DustGrid.x(5), DustGrid.y(5), 8));
    }

    @Test
    void anAmountIsNeverMoreThanThereIsAndNeverNothing() {
        assertEquals("22.8", DustGrid.amount(22.875f));
        assertEquals("3", DustGrid.amount(3f));
        assertEquals("<0.1", DustGrid.amount(0.05f));
    }
}
