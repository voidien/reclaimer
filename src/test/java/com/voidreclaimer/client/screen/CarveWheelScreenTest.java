package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.hull.CarvePatterns;
import org.junit.jupiter.api.Test;

/** The patterns beside the Plate Carver's wheel: the mouse on one points at it, and all of them fit the smallest window clear of the wheel. */
class CarveWheelScreenTest {
    private static final int HALF = CarveWheelScreen.PATTERN / 2;

    @Test
    void theMouseOnAPatternPointsAtIt() {
        for (int count = 0; count <= CarvePatterns.MOST; count++) {
            for (int i = 0; i < count; i++) {
                int x = CarveWheelScreen.patternX(i);
                int y = CarveWheelScreen.patternY(i, count);
                for (int[] corner : new int[][] {{0, 0}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) {
                    assertEquals(i, CarveWheelScreen.patternAt(x + corner[0] * (HALF - 1), y + corner[1] * (HALF - 1), count), "on pattern " + i + " of " + count);
                }
            }
            assertEquals(-1, CarveWheelScreen.patternAt(-CarveWheelScreen.RADIUS, 0, count), "Copy's cell is the wheel's");
        }
        assertEquals(CarveWheelScreen.GAP, CarveWheelScreen.patternAt(CarveWheelScreen.patternX(0) + CarveWheelScreen.STEP / 2.0, CarveWheelScreen.patternY(0, 8), 8), "between two");
        assertEquals(-1, CarveWheelScreen.patternAt(CarveWheelScreen.patternX(0), 0, 0), "with none kept the wheel has the whole window");
    }

    @Test
    void thePatternsFitTheSmallestWindowBesideTheWheel() {
        int most = CarvePatterns.MOST;
        for (int i = 0; i < most; i++) {
            int x = CarveWheelScreen.patternX(i);
            int y = CarveWheelScreen.patternY(i, most);
            assertTrue(x - HALF >= -160 && Math.abs(y) + HALF <= 120, "pattern " + i + " is out of a window of 320 by 240, at " + x + ", " + y);
            assertTrue(x + HALF <= -CarveWheelScreen.RADIUS - CarveWheelScreen.CELL / 2, "pattern " + i + " lies on the wheel");
            for (int j = 0; j < i; j++) {
                assertTrue(Math.max(Math.abs(x - CarveWheelScreen.patternX(j)), Math.abs(y - CarveWheelScreen.patternY(j, most))) >= CarveWheelScreen.PATTERN, "patterns " + i + " and " + j + " overlap");
            }
        }
    }
}
