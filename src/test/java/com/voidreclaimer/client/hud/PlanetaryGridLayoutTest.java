package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    /** The legend (the UI audit's "3-line legend in full mode"): only in the full HUD, and only where its three lines end clear of the bottom. */
    @Test
    void theLegendShowsInTheFullHudWhereItFits() {
        int line = 10;
        // 427 x 240 (1280 x 720 at GUI 3): the map's top is 82, its counts end at 162 + 2 lines.
        int countsEnd = PlanetaryGridLayout.top(240) + PlanetaryGridLayout.SIZE + 5 + 2 * line;
        assertTrue(PlanetaryGridLayout.legendShown(true, countsEnd, line, 240), "fits at 427 x 240 with two count lines");
        assertFalse(PlanetaryGridLayout.legendShown(false, countsEnd, line, 240), "not outside the full HUD");
        assertFalse(PlanetaryGridLayout.legendShown(true, 240 - PlanetaryGridLayout.MARGIN - 3 * line + 1, line, 240), "not a pixel into the bottom margin");
        assertTrue(PlanetaryGridLayout.legendShown(true, 240 - PlanetaryGridLayout.MARGIN - 3 * line, line, 240), "just fits");
    }

    /** Each glyph is drawn in the legend from its own box, the plus made smaller to stand no taller than the line's mark. */
    @Test
    void theLegendsGlyphsFitTheirMark() {
        assertArrayEquals(new int[] {4, 4, 14, 14}, PlanetaryGridLayout.bounds(PlanetaryGridLayout.PLUS));
        assertArrayEquals(new int[] {13, 11, 16, 16}, PlanetaryGridLayout.bounds(PlanetaryGridLayout.TOWER));
        for (List<int[]> glyph : List.of(PlanetaryGridLayout.PLUS, PlanetaryGridLayout.MONOLITH, PlanetaryGridLayout.TOWER)) {
            int[] box = PlanetaryGridLayout.bounds(glyph);
            float scale = PlanetaryGridLayout.legendScale(glyph);
            assertTrue(Math.max(box[2] - box[0], box[3] - box[1]) * scale <= PlanetaryGridLayout.LEGEND_GLYPH + 1e-4, "fits the mark");
            assertTrue(scale <= 1f, "never larger than on the map");
        }
        assertEquals(1f, PlanetaryGridLayout.legendScale(PlanetaryGridLayout.MONOLITH), "a small glyph keeps its size");
    }
}
