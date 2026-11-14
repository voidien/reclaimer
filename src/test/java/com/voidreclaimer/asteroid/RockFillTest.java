package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RockFillTest {
    /** A cube of rock {@code side} blocks across from the origin, and another the same size well apart from it. */
    private static Predicate<BlockPos> twoCubes(int side) {
        return pos -> inCube(pos, BlockPos.ZERO, side) || inCube(pos, new BlockPos(100, 0, 0), side);
    }

    private static boolean inCube(BlockPos pos, BlockPos corner, int side) {
        return pos.getX() >= corner.getX() && pos.getX() < corner.getX() + side && pos.getY() >= corner.getY() && pos.getY() < corner.getY() + side
                && pos.getZ() >= corner.getZ() && pos.getZ() < corner.getZ() + side;
    }

    @Test
    void takesTheWholeRockAndNothingApart() {
        RockFill fill = RockFill.of(new BlockPos(2, 2, 2), twoCubes(5), 500);
        assertTrue(fill.whole());
        assertEquals(125, fill.blocks().size());
        assertEquals(125, new HashSet<>(fill.blocks()).size(), "no block twice");
        assertEquals(new BlockPos(2, 2, 2), fill.blocks().get(0), "the touched block first");
        assertTrue(fill.blocks().stream().allMatch(pos -> pos.getX() < 5), "nothing of the other rock");
    }

    @Test
    void aRockJustTheLimitIsWholeAndOneMoreIsTooBig() {
        assertTrue(RockFill.of(BlockPos.ZERO, twoCubes(5), 125).whole());
        RockFill tooBig = RockFill.of(BlockPos.ZERO, twoCubes(5), 124);
        assertFalse(tooBig.whole());
        assertEquals(124, tooBig.blocks().size());
    }

    @Test
    void blocksTouchingOnlyAtAnEdgeAreTwoRocks() {
        Predicate<BlockPos> rock = pos -> pos.equals(BlockPos.ZERO) || pos.equals(new BlockPos(1, 1, 0));
        assertEquals(1, RockFill.of(BlockPos.ZERO, rock, 500).blocks().size());
    }

    @Test
    void noRockAtTheStartIsAnEmptyFill() {
        RockFill fill = RockFill.of(new BlockPos(50, 0, 0), twoCubes(5), 500);
        assertTrue(fill.whole());
        assertTrue(fill.blocks().isEmpty());
    }
}
