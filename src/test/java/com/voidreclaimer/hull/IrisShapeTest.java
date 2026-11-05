package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class IrisShapeTest {
    /** The area of a polygon (shoelace). */
    private static double area(List<double[]> polygon) {
        double sum = 0;
        for (int i = 0; i < polygon.size(); i++) {
            double[] p = polygon.get(i);
            double[] q = polygon.get((i + 1) % polygon.size());
            sum += p[0] * q[1] - q[0] * p[1];
        }
        return Math.abs(sum) / 2;
    }

    private static double bladeArea(float openness) {
        return IrisShape.blades(openness).stream().mapToDouble(IrisShapeTest::area).sum();
    }

    @Test
    void shutTheBladesCoverTheWholeDoor() {
        assertEquals(4.0, bladeArea(0f), 0.02, "the square from -1 to 1 is 4");
    }

    @Test
    void openTheyAreGoneAndPartwayTheyLeaveARoundHole() {
        assertTrue(IrisShape.blades(1f).isEmpty());
        double hole = Math.PI * IrisShape.aperture(0.5f) * IrisShape.aperture(0.5f);
        assertEquals(4.0 - hole, bladeArea(0.5f), 0.05, "half open leaves a circle of radius 0.71");
    }

    @Test
    void everyBladePointStaysInTheDoor() {
        for (float openness : new float[] {0f, 0.3f, 0.8f}) {
            for (List<double[]> polygon : IrisShape.blades(openness)) {
                for (double[] p : polygon) {
                    assertTrue(Math.abs(p[0]) <= 1 + 1e-9 && Math.abs(p[1]) <= 1 + 1e-9);
                }
            }
        }
    }

    @Test
    void theMiddleClearsFirstAndTheCornersLast() {
        // A 4 x 4 door: the middle four blocks clear before the corners.
        assertFalse(IrisShape.clear(1, 1, 4, 4, 0.3f));
        assertTrue(IrisShape.clear(1, 1, 4, 4, 0.5f), "a middle block's far corner is half the way to a door corner");
        assertFalse(IrisShape.clear(0, 0, 4, 4, 0.9f));
        assertTrue(IrisShape.clear(0, 0, 4, 4, 1f), "fully open, even the corners let a shuttle through");
        assertTrue(IrisShape.clear(0, 0, 1, 1, 1f));
        assertFalse(IrisShape.clear(0, 0, 1, 1, 0.99f));
    }

    @Test
    void aRectangleOpensAsAnOval() {
        // 4 wide, 2 tall: the ends of the long side clear with the corners, not before.
        assertTrue(IrisShape.clear(1, 0, 4, 2, 1f));
        assertFalse(IrisShape.clear(0, 0, 4, 2, 0.99f));
    }
}
