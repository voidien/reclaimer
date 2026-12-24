package com.voidreclaimer.ship.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Which plates share one name, and how large its letters are. */
class PlateLayoutTest {
    /** The size of the joined plate that starts at {@code across}, {@code down} of {@code rows}, '#' a plate. */
    private static PlateLayout.Size at(int across, int down, String... rows) {
        return PlateLayout.size((x, y) -> {
            int row = down + y, column = across + x;
            return row >= 0 && row < rows.length && column >= 0 && column < rows[row].length() && rows[row].charAt(column) == '#';
        });
    }

    @Test
    void aRowIsOnePlateDrawnByItsFirst() {
        assertEquals(new PlateLayout.Size(3, 1), at(0, 0, "###"));
        assertNull(at(1, 0, "###"));
        assertNull(at(2, 0, "###"));
    }

    @Test
    void rowsOfOneWidthAreOnePlate() {
        assertEquals(new PlateLayout.Size(3, 2), at(0, 0, "###", "###"));
        assertNull(at(0, 1, "###", "###"));
    }

    @Test
    void aRowThatSticksOutBeginsAnother() {
        assertEquals(new PlateLayout.Size(3, 1), at(0, 0, "###", "####"));
        assertEquals(new PlateLayout.Size(4, 1), at(0, 1, "###", "####"));
        assertEquals(new PlateLayout.Size(2, 1), at(1, 0, ".##", "###"));
        assertEquals(new PlateLayout.Size(3, 1), at(0, 1, ".##", "###"));
    }

    /** Whatever the shape, each plate lies in exactly one joined plate. */
    @Test
    void everyPlateBelongsToOne() {
        String[] rows = {"##.###", "##.###", "######", ".####.", ".####.", "#....#"};
        int[][] covered = new int[rows.length][6];
        for (int down = 0; down < rows.length; down++) {
            for (int across = 0; across < 6; across++) {
                PlateLayout.Size size = rows[down].charAt(across) == '#' ? at(across, down, rows) : null;
                for (int y = 0; size != null && y < size.high(); y++) {
                    for (int x = 0; x < size.wide(); x++) {
                        covered[down + y][across + x]++;
                    }
                }
            }
        }
        for (int down = 0; down < rows.length; down++) {
            for (int across = 0; across < 6; across++) {
                assertEquals(rows[down].charAt(across) == '#' ? 1 : 0, covered[down][across], "row " + down + ", column " + across);
            }
        }
    }

    @Test
    void lettersStayInsideThePlateAndClearOfEachOther() {
        for (PlateLayout.Size size : new PlateLayout.Size[] {new PlateLayout.Size(1, 1), new PlateLayout.Size(6, 1), new PlateLayout.Size(3, 2)}) {
            for (int pixels : new int[] {6, 60, 190}) {
                PlateLayout.Line name = PlateLayout.name(size, pixels, 8, true);
                PlateLayout.Line number = PlateLayout.number(size, 40, 8, true);
                assertTrue(name.scale() * pixels <= size.wide() - 0.2f, "a name of " + pixels + " on " + size);
                assertTrue(name.up() + 4 * name.scale() <= size.high() / 2f - 0.1f, "the name's top on " + size);
                assertTrue(name.up() - 4 * name.scale() > number.up() + 4 * number.scale(), "the name over the number on " + size);
                assertTrue(number.up() - 4 * number.scale() >= -size.high() / 2f + 0.1f, "the number's foot on " + size);
            }
        }
    }

    /** A plate twice as wide has a long name twice as large, till its height is what holds it back. */
    @Test
    void aWiderPlateHasLargerLetters() {
        float one = PlateLayout.name(new PlateLayout.Size(1, 1), 80, 8, true).scale();
        float four = PlateLayout.name(new PlateLayout.Size(4, 1), 80, 8, true).scale();
        assertTrue(four > 3 * one, one + " and " + four);
        assertEquals(PlateLayout.name(new PlateLayout.Size(20, 1), 80, 8, true).scale(), PlateLayout.name(new PlateLayout.Size(30, 1), 80, 8, true).scale());
    }
}
