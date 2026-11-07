package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.earth.Sectors;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlanetaryGridLayoutTest {
    private static final int WIDTH = 427;
    private static final int HEIGHT = 240;

    @Test
    void theMapFitsTheSmallestScreenAtTheRightEdge() {
        assertEquals(WIDTH - PlanetaryGridLayout.MARGIN, PlanetaryGridLayout.left(WIDTH) + PlanetaryGridLayout.SIZE);
        assertTrue(PlanetaryGridLayout.top(HEIGHT) > 0);
        assertTrue(PlanetaryGridLayout.top(HEIGHT) + PlanetaryGridLayout.SIZE < HEIGHT);
    }

    @Test
    void northIsUpAndWestIsLeft() {
        assertEquals(PlanetaryGridLayout.left(WIDTH), PlanetaryGridLayout.cellX(Sectors.at(-512, -512), WIDTH));
        assertEquals(PlanetaryGridLayout.top(HEIGHT), PlanetaryGridLayout.cellY(Sectors.at(-512, -512), HEIGHT));
        assertTrue(PlanetaryGridLayout.cellX(Sectors.at(300, 0), WIDTH) > PlanetaryGridLayout.cellX(Sectors.at(-300, 0), WIDTH));
        assertTrue(PlanetaryGridLayout.cellY(Sectors.at(0, 300), HEIGHT) > PlanetaryGridLayout.cellY(Sectors.at(0, -300), HEIGHT));
    }

    @Test
    void cellsDoNotTouch() {
        int step = PlanetaryGridLayout.cellX(1, WIDTH) - PlanetaryGridLayout.cellX(0, WIDTH);
        assertEquals(PlanetaryGridLayout.CELL + PlanetaryGridLayout.GAP, step);
        assertEquals(PlanetaryGridLayout.SIZE, PlanetaryGridLayout.cellX(Sectors.COUNT - 1, WIDTH) + PlanetaryGridLayout.CELL - PlanetaryGridLayout.left(WIDTH));
    }

    @Test
    void theGlyphsStayInsideTheCellClearOfTheOutline() {
        for (List<int[]> glyph : List.of(PlanetaryGridLayout.PLUS, PlanetaryGridLayout.MONOLITH, PlanetaryGridLayout.TOWER)) {
            assertTrue(!glyph.isEmpty());
            for (int[] r : glyph) {
                assertTrue(r[0] < r[2] && r[1] < r[3], "a rectangle is empty");
                assertTrue(r[0] >= 2 && r[1] >= 2, "a glyph touches the outline");
                assertTrue(r[2] <= PlanetaryGridLayout.CELL - 2 && r[3] <= PlanetaryGridLayout.CELL - 2, "a glyph touches the outline");
            }
        }
    }

    @Test
    void theGlyphsNeverCoverEachOther() {
        Set<Integer> filled = new HashSet<>();
        for (List<int[]> glyph : List.of(PlanetaryGridLayout.PLUS, PlanetaryGridLayout.MONOLITH, PlanetaryGridLayout.TOWER)) {
            for (int[] r : glyph) {
                for (int x = r[0]; x < r[2]; x++) {
                    for (int y = r[1]; y < r[3]; y++) {
                        assertTrue(filled.add(x * PlanetaryGridLayout.CELL + y), "pixel " + x + "," + y + " is filled twice");
                    }
                }
            }
        }
    }
}
