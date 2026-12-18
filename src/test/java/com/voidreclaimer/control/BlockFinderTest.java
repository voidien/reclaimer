package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Which block entity keeps an id when more than one holds it ({@link BlockFinder#choose}): the one at the last place first, else the one
 * nearest the last world point, the rest copies; one out of reach is neither, and the order they were seen in never changes the choice.
 */
class BlockFinderTest {
    private static final BlockPos LAST = new BlockPos(10, 64, 10);
    private static final Vec3 WORLD = Vec3.atCenterOf(LAST);

    private static BlockFinder.Seen<String> seen(String name, BlockPos place, Vec3 world) {
        return new BlockFinder.Seen<>(name, place, world);
    }

    @Test
    void aLastPlaceInTheWorldWhoseChunkIsNotLoadedIsNotSearchedRound() {
        // The block may still stand there: a copy nearby must not take its id meanwhile.
        assertFalse(BlockFinder.searches(false, false));
        assertTrue(BlockFinder.searches(false, true));
        // Aboard, the plot's chunk is gone once the ship is set down, and the block is then in the world near the last point.
        assertTrue(BlockFinder.searches(true, false));
        assertTrue(BlockFinder.searches(true, true));
    }

    @Test
    void theOneAtTheLastPlaceKeepsItOverANearerOne() {
        // Aboard, a block's place is in the plot, far from where it is in the world: the last place still wins.
        var atPlace = seen("at place", LAST, WORLD.add(9, 0, 0));
        var nearer = seen("nearer", new BlockPos(11, 64, 10), WORLD.add(0.2, 0, 0));
        var choice = BlockFinder.choose(LAST, WORLD, BlockFinder.REACH, List.of(nearer, atPlace));
        assertEquals("at place", choice.keeper().orElseThrow().thing());
        assertEquals(List.of(nearer), choice.copies());
    }

    @Test
    void theNearestKeepsItAndTheRestAreCopies() {
        var far = seen("far", new BlockPos(1_000_000, 70, 0), WORLD.add(6, 0, 0));
        var near = seen("near", new BlockPos(1_000_000, 70, 5), WORLD.add(0, 2, 0));
        var nearest = seen("nearest", new BlockPos(1_000_000, 70, 9), WORLD.add(0, 0, -1));
        var choice = BlockFinder.choose(LAST, WORLD, BlockFinder.REACH, List.of(far, nearest, near));
        assertEquals("nearest", choice.keeper().orElseThrow().thing());
        assertEquals(2, choice.copies().size());
        assertTrue(choice.copies().containsAll(List.of(far, near)));
    }

    @Test
    void oneOutOfReachIsNeitherKeptNorACopy() {
        var out = seen("out", new BlockPos(0, 64, 40), WORLD.add(0, 0, BlockFinder.REACH + 0.5));
        var choice = BlockFinder.choose(LAST, WORLD, BlockFinder.REACH, List.of(out));
        assertTrue(choice.keeper().isEmpty());
        assertTrue(choice.copies().isEmpty());
        var in = seen("in", new BlockPos(0, 64, 30), WORLD.add(0, 0, BlockFinder.REACH - 0.5));
        choice = BlockFinder.choose(LAST, WORLD, BlockFinder.REACH, List.of(out, in));
        assertEquals("in", choice.keeper().orElseThrow().thing());
        assertTrue(choice.copies().isEmpty());
    }

    @Test
    void nothingHoldingItKeepsNothing() {
        var choice = BlockFinder.choose(LAST, WORLD, BlockFinder.REACH, List.<BlockFinder.Seen<String>>of());
        assertTrue(choice.keeper().isEmpty());
        assertTrue(choice.copies().isEmpty());
    }

    @Test
    void theOrderSeenNeverChangesTheChoice() {
        // Two at the same distance: the place decides, whichever chunk was read first.
        var a = seen("a", new BlockPos(10, 64, 12), WORLD.add(0, 0, 2));
        var b = seen("b", new BlockPos(10, 64, 8), WORLD.add(0, 0, -2));
        var c = seen("c", new BlockPos(14, 64, 10), WORLD.add(4, 0, 0));
        Random random = new Random(46);
        String first = null;
        for (int i = 0; i < 20; i++) {
            List<BlockFinder.Seen<String>> order = new ArrayList<>(List.of(a, b, c));
            Collections.shuffle(order, random);
            var choice = BlockFinder.choose(LAST, WORLD, BlockFinder.REACH, order);
            String kept = choice.keeper().orElseThrow().thing();
            first = first == null ? kept : first;
            assertEquals(first, kept, "the keeper changed with the order " + order);
            assertEquals(2, choice.copies().size());
        }
    }
}
