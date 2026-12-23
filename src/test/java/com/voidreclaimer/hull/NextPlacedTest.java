package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class NextPlacedTest {
    /** The mark lies flat on the front it names, is centred there, and its four edges close. */
    @Test
    void theMarkIsAClosedDiamondOnTheFrontItNames() {
        for (Direction front : Direction.values()) {
            float[] edges = NextPlaced.frontMark(front);
            assertEquals(24, edges.length);
            float[] middle = new float[3];
            for (int i = 0; i < 24; i += 3) {
                double depth = (edges[i] - 0.5) * front.getStepX() + (edges[i + 1] - 0.5) * front.getStepY() + (edges[i + 2] - 0.5) * front.getStepZ();
                assertEquals(0.5, depth, 1.0e-6, front + ", point " + i / 3);
                for (int axis = 0; axis < 3; axis++) {
                    middle[axis] += edges[i + axis] / 8;
                }
            }
            assertEquals(0.5 + front.getStepX() * 0.5, middle[0], 1.0e-6, front + " is off its middle");
            assertEquals(0.5 + front.getStepY() * 0.5, middle[1], 1.0e-6, front + " is off its middle");
            assertEquals(0.5 + front.getStepZ() * 0.5, middle[2], 1.0e-6, front + " is off its middle");
            for (int edge = 0; edge < 4; edge++) {
                double length = 0;
                for (int axis = 0; axis < 3; axis++) {
                    assertEquals(edges[edge * 6 + 3 + axis], edges[(edge + 1) % 4 * 6 + axis], 1.0e-6, front + ": edge " + edge + " does not meet the next");
                    length += Math.pow(edges[edge * 6 + 3 + axis] - edges[edge * 6 + axis], 2);
                }
                assertEquals(0.125, length, 1.0e-6, front + ": edge " + edge + " has no length");
            }
        }
    }
}
