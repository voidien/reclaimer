package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class CoverageGlyphTest {
    /** Each cross shows all six ways of its readout, each once. */
    @Test
    void everyWayHasOneArrow() {
        for (List<CoverageGlyph.Arrow> arrows : List.of(CoverageGlyph.MOVE, CoverageGlyph.TURN)) {
            Set<Integer> ways = new TreeSet<>();
            for (CoverageGlyph.Arrow arrow : arrows) {
                assertTrue(ways.add(arrow.way()), "way " + arrow.way() + " twice");
            }
            assertEquals(Set.of(0, 1, 2, 3, 4, 5), ways);
        }
    }

    /** The arrows of a cross, and its centre dot, lie in the square and never share a pixel, so each reads alone. */
    @Test
    void noTwoArrowsMeetAndAllLieInTheSquare() {
        for (List<CoverageGlyph.Arrow> arrows : List.of(CoverageGlyph.MOVE, CoverageGlyph.TURN)) {
            Map<Integer, CoverageGlyph.Shape> taken = new HashMap<>();
            List<CoverageGlyph.Shape> shapes = new java.util.ArrayList<>(arrows.stream().map(CoverageGlyph.Arrow::shape).toList());
            shapes.add(CoverageGlyph.Shape.CENTRE);
            for (CoverageGlyph.Shape shape : shapes) {
                int count = 0;
                for (int[] row : CoverageGlyph.rows(shape)) {
                    assertTrue(row[0] >= 0 && row[1] <= CoverageGlyph.SIZE && row[0] < row[1], shape + ": a row in the square");
                    assertTrue(row[2] >= 0 && row[2] < CoverageGlyph.SIZE, shape + ": a row in the square");
                    for (int x = row[0]; x < row[1]; x++) {
                        CoverageGlyph.Shape other = taken.put(row[2] * CoverageGlyph.SIZE + x, shape);
                        assertTrue(other == null, shape + " meets " + other + " at " + x + "," + row[2]);
                        count++;
                    }
                }
                assertTrue(shape == CoverageGlyph.Shape.CENTRE || count >= 3, shape + " is big enough to read: " + count + " px");
            }
        }
    }

    /** Each arrow points the way it shows: the readout's forward and nose up at the top, left at the left, and so on. */
    @Test
    void theArrowsPointTheirWays() {
        assertEquals(CoverageGlyph.Shape.TOP, shapeOf(CoverageGlyph.MOVE, 0), "forward");
        assertEquals(CoverageGlyph.Shape.BOTTOM, shapeOf(CoverageGlyph.MOVE, 1), "back");
        assertEquals(CoverageGlyph.Shape.RIGHT, shapeOf(CoverageGlyph.MOVE, 2), "right");
        assertEquals(CoverageGlyph.Shape.LEFT, shapeOf(CoverageGlyph.MOVE, 3), "left");
        assertEquals(CoverageGlyph.Shape.MIDDLE_UP, shapeOf(CoverageGlyph.MOVE, 4), "up");
        assertEquals(CoverageGlyph.Shape.MIDDLE_DOWN, shapeOf(CoverageGlyph.MOVE, 5), "down");
        assertEquals(CoverageGlyph.Shape.CORNER_RIGHT, shapeOf(CoverageGlyph.TURN, 0), "roll right");
        assertEquals(CoverageGlyph.Shape.CORNER_LEFT, shapeOf(CoverageGlyph.TURN, 1), "roll left");
        assertEquals(CoverageGlyph.Shape.TOP, shapeOf(CoverageGlyph.TURN, 2), "nose up");
        assertEquals(CoverageGlyph.Shape.BOTTOM, shapeOf(CoverageGlyph.TURN, 3), "nose down");
        assertEquals(CoverageGlyph.Shape.LEFT, shapeOf(CoverageGlyph.TURN, 4), "yaw left");
        assertEquals(CoverageGlyph.Shape.RIGHT, shapeOf(CoverageGlyph.TURN, 5), "yaw right");
    }

    /** A cell is as wide as the cross, or its caption where that is wider. */
    @Test
    void aCellFitsItsCaption() {
        assertEquals(CoverageGlyph.SIZE, CoverageGlyph.cellWidth(4));
        assertEquals(30, CoverageGlyph.cellWidth(30));
        assertEquals(24 + CoverageGlyph.CELL_GAP + CoverageGlyph.SIZE, CoverageGlyph.width(24, 9));
    }

    private static CoverageGlyph.Shape shapeOf(List<CoverageGlyph.Arrow> arrows, int way) {
        return arrows.stream().filter(a -> a.way() == way).findFirst().orElseThrow().shape();
    }
}
