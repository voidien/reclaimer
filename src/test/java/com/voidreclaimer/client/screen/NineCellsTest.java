package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A kit frame is at most nine pieces, whatever its size (kit-frame-one-draw): vanilla's tiles made it thousands of draws a frame. */
class NineCellsTest {
    private static List<NineCells.Cell> thin(int width, int height) {
        return NineCells.of(width, height, 12, 12, 4, 4, 4, 4);
    }

    @Test
    void thePiecesCoverTheAreaOnceAndAreNineAtMost() {
        for (int[] size : new int[][] {{410, 244}, {12, 12}, {9, 300}, {8, 8}, {7, 5}, {1, 1}}) {
            int[][] covered = new int[size[0]][size[1]];
            List<NineCells.Cell> cells = thin(size[0], size[1]);
            assertTrue(cells.size() <= 9, cells.size() + " pieces for " + size[0] + " x " + size[1]);
            for (NineCells.Cell cell : cells) {
                for (int x = cell.x(); x < cell.x() + cell.width(); x++) {
                    for (int y = cell.y(); y < cell.y() + cell.height(); y++) {
                        covered[x][y]++;
                    }
                }
            }
            for (int[] column : covered) {
                for (int times : column) {
                    assertEquals(1, times, "a pixel of " + size[0] + " x " + size[1]);
                }
            }
        }
    }

    @Test
    void theCornersKeepTheirSizeAndTheMiddleShowsTheSpritesMiddle() {
        List<NineCells.Cell> cells = thin(410, 244);
        assertEquals(new NineCells.Cell(0, 0, 4, 4, 0, 0, 4, 4), cells.get(0));
        assertEquals(new NineCells.Cell(4, 0, 402, 4, 4, 0, 4, 4), cells.get(1));
        assertEquals(new NineCells.Cell(4, 4, 402, 236, 4, 4, 4, 4), cells.get(4));
        assertEquals(new NineCells.Cell(406, 240, 4, 4, 8, 8, 4, 4), cells.get(8));
        assertTrue(thin(0, 20).isEmpty(), "nothing to draw");
    }

    /** The checkout: Gradle's full test task runs elsewhere. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void theKitsPanelIsDrawnThisWay() throws Exception {
        String kit = Files.readString(root().resolve("src/main/java/com/voidreclaimer/client/screen/Kit.java"));
        assertTrue(kit.contains(" frame(graphics, THIN_PANEL,"), "Kit.panel draws its frame in one go");
        assertFalse(kit.contains(" sprite(graphics, THIN_PANEL,"), "not by vanilla's tiles");
    }
}
