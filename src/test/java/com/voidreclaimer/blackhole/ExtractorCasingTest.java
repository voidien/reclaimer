package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** The Matter Extractor's casing: a 3 x 3 x 3 cube in front of it, the extractor in the middle of its near face, for every facing. */
class ExtractorCasingTest {
    private static final BlockPos AT = new BlockPos(100, 64, -40);

    @Test
    void theCasingIsTheCubeInFrontOfTheExtractorButItsOwnCell() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            List<BlockPos> casing = ExtractorCasing.casing(AT, facing);
            Set<BlockPos> cells = new HashSet<>(casing);
            assertEquals(26, casing.size(), facing.toString());
            assertEquals(26, cells.size(), "a cell twice, facing " + facing);
            assertFalse(cells.contains(AT), "the extractor's own cell, facing " + facing);
            BlockPos centre = ExtractorCasing.centre(AT, facing);
            assertEquals(AT.relative(facing), centre, "the cube's middle is one in front of it, facing " + facing);
            for (BlockPos cell : casing) {
                assertTrue(Math.abs(cell.getX() - centre.getX()) <= 1 && Math.abs(cell.getY() - centre.getY()) <= 1
                        && Math.abs(cell.getZ() - centre.getZ()) <= 1, cell + " is outside the cube, facing " + facing);
            }
            assertTrue(cells.contains(centre), "the cube's middle is casing too, facing " + facing);
            assertFalse(cells.contains(AT.relative(facing.getOpposite())), "a cell behind it, facing " + facing);
        }
    }
}
