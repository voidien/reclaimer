package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/**
 * The cells of a reach near some boxes ({@link NearCells}), which a parked big body's sweep reads its ship's blocks from
 * ({@code Holds.partsNear}; n1210r-idea-held-client-worst): a cell is near where a box grown by the margin overlaps it, by the floors of
 * its corners as {@code Holds.parts} walks the reach, on both sides of the origin; a cell outside the reach never is.
 */
class NearCellsTest {
    @Test
    void aCellIsNearWhereAGrownBoxOverlapsIt() {
        AABB reach = new AABB(-10.0, -10.0, -10.0, 10.0, 10.0, 10.0);
        NearCells near = NearCells.of(reach, List.of(new AABB(0.2, 0.2, 0.2, 1.8, 1.8, 1.8)), 0.3);
        // Grown, the box runs from -0.1 to 2.1 along each axis: cells -1 to 2.
        assertTrue(near.has(-1, -1, -1));
        assertTrue(near.has(2, 2, 2));
        assertTrue(near.has(0, 1, 2));
        assertFalse(near.has(3, 0, 0));
        assertFalse(near.has(0, -2, 0));
        assertFalse(near.has(0, 0, 3));
        assertEquals(4 * 4 * 4, near.count());
    }

    @Test
    void aCellOutsideTheReachIsNeverNear() {
        AABB reach = new AABB(0.0, 0.0, 0.0, 4.0, 4.0, 4.0);
        NearCells near = NearCells.of(reach, List.of(new AABB(-3.0, -3.0, -3.0, 9.0, 9.0, 9.0)), 0.5);
        assertTrue(near.has(0, 0, 0));
        assertTrue(near.has(4, 4, 4));
        assertFalse(near.has(-1, 0, 0));
        assertFalse(near.has(0, 5, 0));
        assertFalse(near.has(0, 0, -1));
        assertEquals(5 * 5 * 5, near.count());
    }

    /** Random reaches and boxes either side of the origin, every cell of the reach and a ring past it set against the rule read plainly. */
    @Test
    void everyCellIsNearExactlyWhereTheRuleSays() {
        Random random = new Random(1210L);
        for (int round = 0; round < 200; round++) {
            double x = random.nextDouble() * 200.0 - 100.0, y = random.nextDouble() * 200.0 - 100.0, z = random.nextDouble() * 200.0 - 100.0;
            AABB reach = new AABB(x, y, z, x + random.nextDouble() * 20.0, y + random.nextDouble() * 12.0, z + random.nextDouble() * 20.0);
            List<AABB> boxes = new ArrayList<>();
            for (int i = random.nextInt(6); i >= 0; i--) {
                double bx = x - 3.0 + random.nextDouble() * 26.0, by = y - 3.0 + random.nextDouble() * 18.0, bz = z - 3.0 + random.nextDouble() * 26.0;
                boxes.add(new AABB(bx, by, bz, bx + random.nextDouble() * 4.0, by + random.nextDouble() * 4.0, bz + random.nextDouble() * 4.0));
            }
            double margin = random.nextDouble();
            NearCells near = NearCells.of(reach, boxes, margin);
            int count = 0;
            for (int cx = Mth.floor(reach.minX) - 2; cx <= Mth.floor(reach.maxX) + 2; cx++) {
                for (int cy = Mth.floor(reach.minY) - 2; cy <= Mth.floor(reach.maxY) + 2; cy++) {
                    for (int cz = Mth.floor(reach.minZ) - 2; cz <= Mth.floor(reach.maxZ) + 2; cz++) {
                        boolean expected = inReach(reach, cx, cy, cz) && overlaps(boxes, margin, cx, cy, cz);
                        assertEquals(expected, near.has(cx, cy, cz), "round " + round + ", cell " + cx + " " + cy + " " + cz);
                        count += expected ? 1 : 0;
                    }
                }
            }
            assertEquals(count, near.count(), "round " + round + ": no cell is marked outside the reach");
        }
    }

    /** A long row of boxes lying across the diagonal of its reach is near a small share of that reach's cells, which is what it saves. */
    @Test
    void aLongRowAcrossItsReachIsNearFewOfItsCells() {
        List<AABB> boxes = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            boxes.add(new AABB(i * 3.0, 0.0, i * 3.0, i * 3.0 + 3.0, 3.0, i * 3.0 + 3.0));
        }
        AABB reach = new AABB(0.0, 0.0, 0.0, 30.0, 3.0, 30.0);
        NearCells near = NearCells.of(reach, boxes, 0.73);
        int all = 31 * 4 * 31;
        assertTrue(near.count() < all / 4, near.count() + " of " + all);
    }

    private static boolean inReach(AABB reach, int x, int y, int z) {
        return x >= Mth.floor(reach.minX) && x <= Mth.floor(reach.maxX) && y >= Mth.floor(reach.minY) && y <= Mth.floor(reach.maxY)
                && z >= Mth.floor(reach.minZ) && z <= Mth.floor(reach.maxZ);
    }

    private static boolean overlaps(List<AABB> boxes, double margin, int x, int y, int z) {
        for (AABB box : boxes) {
            AABB grown = box.inflate(margin);
            if (x >= Mth.floor(grown.minX) && x <= Mth.floor(grown.maxX) && y >= Mth.floor(grown.minY) && y <= Mth.floor(grown.maxY)
                    && z >= Mth.floor(grown.minZ) && z <= Mth.floor(grown.maxZ)) {
                return true;
            }
        }
        return false;
    }
}
