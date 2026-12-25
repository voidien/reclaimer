package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Where a shelf's things are drawn is where a click finds them, and they fit there. */
class ShelfLayoutTest {
    @Test
    void aClickOnAThingFindsItsPlace() {
        for (ShelfBlock.Layout layout : List.of(ShelfBlock.Layout.SHELF, ShelfBlock.Layout.HOOKS)) {
            for (int place = 0; place < layout.places(); place++) {
                assertEquals(place, layout.place(layout.across(place), layout.up(place)), layout + " " + place);
            }
        }
        assertEquals(0, ShelfBlock.Layout.SHELF.place(-0.01, 1.01), "a click on its very corner");
        assertEquals(5, ShelfBlock.Layout.SHELF.place(1, 0));
    }

    @Test
    void thingsFitBesideAndAboveEachOther() {
        for (ShelfBlock.Layout layout : List.of(ShelfBlock.Layout.SHELF, ShelfBlock.Layout.HOOKS)) {
            float half = layout.size() / 32;
            assertTrue(layout.size() / 16 <= 1f / layout.columns(), layout + ": one runs into the next");
            for (int place = 0; place < layout.places(); place++) {
                assertTrue(layout.up(place) - half >= 0 && layout.up(place) + half <= 1, layout + " " + place + " is out of its block");
            }
            assertTrue(layout.apart() >= layout.size(), layout + ": one runs into the one above");
        }
        // The boards of the model (tools/art/models/specs/block/wall_shelf.js) are 1 and 9 high: a thing stands on them, neither sunk in nor afloat.
        for (int place = 0; place < 6; place++) {
            float foot = ShelfBlock.Layout.SHELF.up(place) * 16 - ShelfBlock.Layout.SHELF.size() / 2;
            assertEquals(place < 3 ? 9 : 1, foot, 0.05, "the foot of place " + place);
        }
    }
}
