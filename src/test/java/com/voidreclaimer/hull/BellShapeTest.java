package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/** An Engine Bell's lines: inside its own square, opening from throat to lip, and never into what stands behind it. */
class BellShapeTest {
    @Test
    void theWallOpensFromTheThroatToTheLip() {
        for (int size = 1; size <= BellSquares.MOST; size++) {
            for (int rows = 1; rows <= BellShape.rows(size); rows++) {
                float length = BellShape.length(size, rows);
                assertTrue(length <= 16 * rows, size + " in " + rows + " rows is " + length);
                float before = BellShape.throat(size) - 0.001f;
                for (float at = BellShape.throatAt(length); at <= length; at += 0.5f) {
                    float radius = BellShape.wall(size, length, at);
                    assertTrue(radius > before && radius < 8 * size, size + " at " + at);
                    before = radius;
                }
                assertTrue(BellShape.throat(size) < BellShape.chamber(size) && BellShape.chamber(size) < BellShape.lip(size));
            }
        }
        assertEquals(1, BellShape.rows(1), "the smallest stays in its own block");
    }

    /** Each block's boxes stay in the block, hold its mount, and lie the way the bell does. */
    @Test
    void whatABlockTakesUpIsInTheBlock() {
        for (Direction facing : Direction.values()) {
            for (int size = 1; size <= BellSquares.MOST; size++) {
                for (int across = 0; across < size; across++) {
                    for (int up = 0; up < size; up++) {
                        AABB box = BellShape.boxes(facing, new BellSquares.Place(size, across, up)).bounds();
                        assertTrue(new AABB(0, 0, 0, 1, 1, 1).contains(box.getCenter()) && box.getXsize() <= 1 && box.getYsize() <= 1 && box.getZsize() <= 1);
                        double foot = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.min(facing.getAxis()) : 1 - box.max(facing.getAxis());
                        assertEquals(0, foot, 1e-6, facing + ": the mount lies against what the bell is on");
                    }
                }
            }
        }
        // Blocks across from each other in a bell are each other's mirror image.
        for (int across = 0; across < 6; across++) {
            AABB one = BellShape.boxes(Direction.NORTH, new BellSquares.Place(6, across, 2)).bounds();
            AABB other = BellShape.boxes(Direction.NORTH, new BellSquares.Place(6, 5 - across, 3)).bounds();
            assertEquals(one.minZ, other.minZ, 1e-6);
        }
    }
}
