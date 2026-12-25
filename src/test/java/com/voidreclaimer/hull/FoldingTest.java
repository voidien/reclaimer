package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** How a Hangar Door folds: what is joined stays joined, and an open door leaves its opening clear. */
class FoldingTest {
    private static final float NEAR = 1e-4f;
    private static final float[] WAYS = {0f, 0.2f, 0.5f, 0.9f, 1f};

    @Test
    void aShutDoorIsWhereItWasBuilt() {
        for (int width : new int[] {1, 4, 7, 16}) {
            for (int at = 0; at < width; at++) {
                assertEquals(at + 0.25f, Folding.zigzag(2 * at, width, 0f).fromFrame(at + 0.25f, 0.05f), NEAR);
                assertEquals(0.05f, Folding.zigzag(2 * at + 1, width, 0f).outOf(at + 0.75f, 0.05f), NEAR);
                assertEquals(at + 0.25f, Folding.half(at < width / 2f, width, 0f).fromFrame(at + 0.25f, 0.05f), NEAR);
                assertEquals(0.05f, Folding.half(at < width / 2f, width, 0f).outOf(at + 0.25f, 0.05f), NEAR);
            }
        }
    }

    /** The zigzag's leaves meet end to end, its free end is where the opening has cleared to, and it never leaves the door's own row of blocks. */
    @Test
    void theZigzagStaysJoinedInItsRowAndFoldsIntoTheWall() {
        for (float openness : WAYS) {
            for (int at = 0; at < 12; at++) {
                Folding.Leaf leaf = Folding.zigzag(at, 6, openness);
                float end = (at + 1) * Folding.LEAF;
                if (at < 11) {
                    Folding.Leaf next = Folding.zigzag(at + 1, 6, openness);
                    assertEquals(leaf.fromFrame(end, 0f), next.fromFrame(end, 0f), NEAR, "leaf " + at + " meets the next at " + openness);
                    assertEquals(leaf.outOf(end, 0f), next.outOf(end, 0f), NEAR, "on the same side of the door");
                } else {
                    assertEquals(6 * (1f - openness), leaf.fromFrame(6, 0f), Folding.THICK / 2 + NEAR, "the free end at " + openness);
                }
                for (float shut : new float[] {end - Folding.LEAF, end}) {
                    assertTrue(Math.abs(leaf.outOf(shut, 0f)) <= Folding.LEAF / 2 + NEAR, "well inside the door's own row of blocks");
                }
            }
        }
    }

    /** Open, no corner of any leaf is left in the opening, whichever way it folds. */
    @Test
    void anOpenDoorLeavesItsOpeningClear() {
        for (int width : new int[] {1, 2, 5, 16}) {
            for (int at = 0; at < width; at++) {
                for (float shut : new float[] {at, at + 1}) {
                    for (float side : new float[] {-Folding.THICK / 2, Folding.THICK / 2}) {
                        assertTrue(Folding.zigzag(2 * at + 1, width, 1f).fromFrame(at + 1, side) <= NEAR, "the zigzag, " + at + " of " + width);
                        assertTrue(Folding.zigzag(2 * at, width, 1f).fromFrame(at, side) <= NEAR, "the zigzag, " + at + " of " + width);
                        assertTrue(Folding.half(shut <= width / 2f, width, 1f).fromFrame(shut, side) <= NEAR, "a half, " + at + " of " + width);
                    }
                }
            }
        }
    }

    /**
     * The two halves stay hinged to within their thickness, their free end goes ahead of the opening as it clears, and open they lie on the wall, one
     * on the other, and stand out from it by no more than a texel or two (the owner's word of 2026-12-25: thin, and out of the way).
     */
    @Test
    void theHalvesFoldFlatOnTheWall() {
        for (float openness : WAYS) {
            Folding.Leaf first = Folding.half(true, 6, openness);
            Folding.Leaf second = Folding.half(false, 6, openness);
            assertTrue(Math.hypot(second.fromFrame(3, 0f) - first.fromFrame(3, 0f), second.outOf(3, 0f) - first.outOf(3, 0f)) <= Folding.THICK + NEAR, "hinged at " + openness);
            assertTrue(second.fromFrame(6, 0f) <= 6 * (1f - openness) + Folding.THICK + NEAR, "the free end is out of what is open at " + openness);
        }
        Folding.Leaf first = Folding.half(true, 6, 1f);
        Folding.Leaf second = Folding.half(false, 6, 1f);
        assertEquals(-3f, first.fromFrame(3, 0f), NEAR, "the first half lies along the wall");
        assertEquals(0f, second.fromFrame(6, 0f), NEAR, "and the second on it, its free end at the frame");
        for (float side : new float[] {-Folding.THICK / 2, Folding.THICK / 2}) {
            assertTrue(first.outOf(1, side) > Folding.WALL && first.outOf(3, side) > Folding.WALL, "in front of the wall, not in it");
            assertTrue(second.outOf(4, side) < Folding.WALL + 2.5f / 16f, "by no more than the two of them");
        }
        assertEquals(Folding.THICK, second.outOf(4, 0f) - first.outOf(2, 0f), NEAR, "one on the other");
    }

    /** What halves need clear in front of the door and of the wall they come to lie on: no farther than they reach. */
    @Test
    void whatTheHalvesSweep() {
        assertTrue(Folding.swept(1).stream().allMatch(cell -> cell[1] == 1), "a door one block long needs only the row in front");
        List<int[]> four = Folding.swept(4);
        assertTrue(four.stream().allMatch(cell -> cell[1] <= 3 && cell[0] >= -2 && cell[0] < 4), "within half the door and the hinge's way out");
        assertTrue(four.stream().anyMatch(cell -> cell[0] == -2 && cell[1] == 1), "where they lie open, on the wall");
        assertTrue(four.stream().noneMatch(cell -> cell[0] == 3), "the end of the door rises before the fold gets there");
    }

    @Test
    void aCutSideEndsAtThePlane() {
        float[] square = {0, 0, 0, 2, 4, 2, 4, 0};
        assertArrayEquals(new float[] {0, 0, 0, 2, 1, 2, 1, 0}, Folding.cut(square, 2, 0, 1f, false), NEAR);
        assertArrayEquals(new float[] {1, 2, 4, 2, 4, 0, 1, 0}, Folding.cut(square, 2, 0, 1f, true), NEAR);
        assertArrayEquals(square, Folding.cut(square, 2, 0, -1f, true), NEAR);
        assertEquals(0, Folding.cut(square, 2, 0, 5f, true).length);
        assertEquals(5 * 2, Folding.cut(new float[] {0, 0, 0, 2, 2, 2, 2, 0}, 2, 0, 0f, true).length + 2, "a corner on the plane is kept once");
    }

    @Test
    void aWrenchGoesThroughEveryFold() {
        for (boolean up : new boolean[] {true, false}) {
            DoorFold away = DoorFold.ZIGZAG.next(up);
            assertEquals(up ? DoorFold.HALVES : DoorFold.HALVES_BACK, away, "first away from who holds the wrench");
            assertEquals(away.turned(), away.next(up));
            assertEquals(DoorFold.ZIGZAG, away.turned().next(up));
        }
    }
}
