package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MarkerShapeTest {
    @Test
    void everyKindOfMarkHasAShapeOfItsOwn() {
        List<MarkerShape> kinds = MarkerShape.KINDS;
        for (int i = 0; i < kinds.size(); i++) {
            for (int j = i + 1; j < kinds.size(); j++) {
                assertNotEquals(kinds.get(i).rows(), kinds.get(j).rows(), "kinds " + i + " and " + j + " share the shape " + kinds.get(i));
            }
        }
    }

    @Test
    void everyShapeIsCentredAndClearOfItsLabel() {
        for (MarkerShape shape : MarkerShape.KINDS) {
            Set<Long> pixels = pixels(shape);
            assertTrue(pixels.contains(key(0, 0)) || shape.rows().get(MarkerShape.HALF).contains("#"), shape + " has nothing on its middle row");
            for (long pixel : pixels) {
                int x = (int) (pixel >> 32);
                int y = (int) pixel;
                assertTrue(pixels.contains(key(-x, y)), shape + " is not the same both sides at " + x + ", " + y);
                // A label starts 5 px under the mark, or ends 3 px over it (12 px up, 9 px high).
                assertTrue(y < 5 && y > -3, shape + " reaches a label at row " + y);
            }
        }
    }

    @Test
    void theFillsDrawExactlyTheShape() {
        for (MarkerShape shape : MarkerShape.KINDS) {
            Set<Long> drawn = new HashSet<>();
            for (int[] span : shape.spans()) {
                assertTrue(span[0] < span[2], shape + " has an empty fill");
                for (int x = span[0]; x < span[2]; x++) {
                    assertTrue(drawn.add(key(x, span[1])), shape + " fills " + x + ", " + span[1] + " twice");
                }
            }
            assertEquals(pixels(shape), drawn, shape.name());
        }
    }

    private static Set<Long> pixels(MarkerShape shape) {
        Set<Long> out = new HashSet<>();
        for (int row = 0; row < MarkerShape.SIZE; row++) {
            String line = shape.rows().get(row);
            for (int column = 0; column < MarkerShape.SIZE; column++) {
                if (line.charAt(column) == '#') {
                    out.add(key(column - MarkerShape.HALF, row - MarkerShape.HALF));
                }
            }
        }
        return out;
    }

    private static long key(int x, int y) {
        return ((long) x << 32) | (y & 0xFFFFFFFFL);
    }

    /** A debris rock's mark is the full five pixels across and down, not the three-pixel dot it was (n1119j-rock-mark-size). */
    @Test
    void aRockMarkIsTheFullFivePixels() {
        List<String> rows = MarkerShape.ROCK.rows();
        assertEquals("#####", rows.get(MarkerShape.HALF), "a rock mark's middle row is not five pixels across");
        for (String row : rows) {
            assertEquals('#', row.charAt(MarkerShape.HALF), "a rock mark's middle column is not five pixels down: " + rows);
        }
        assertNotEquals(0xFF000000 & MarkerShape.OUTLINE, 0, "the outline round a rock mark is see-through");
    }
}
