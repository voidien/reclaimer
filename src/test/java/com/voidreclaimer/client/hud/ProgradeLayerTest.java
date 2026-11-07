package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The prograde and retrograde marks: whole, centred, and told apart by their shape. */
class ProgradeLayerTest {
    @Test
    void bothMarksAreSquareAndCentred() {
        for (List<String> shape : List.of(ProgradeLayer.PROGRADE, ProgradeLayer.RETROGRADE)) {
            assertEquals(ProgradeLayer.SIZE, shape.size(), "rows");
            for (String row : shape) {
                assertEquals(ProgradeLayer.SIZE, row.length(), "a row: " + row);
                assertTrue(row.matches("[.#]+"), "a row of pixels: " + row);
                assertEquals(new StringBuilder(row).reverse().toString(), row, "mirrored left to right, so it centres on its point: " + row);
            }
            // The ring's middle row crosses the centre column with a gap either side: the mark's point is its centre.
            assertEquals('#', shape.get(ProgradeLayer.HALF).charAt(ProgradeLayer.HALF), "a pixel on the point itself");
        }
    }

    @Test
    void theTwoMarksDiffer() {
        assertNotEquals(ProgradeLayer.PROGRADE, ProgradeLayer.RETROGRADE);
    }
}
