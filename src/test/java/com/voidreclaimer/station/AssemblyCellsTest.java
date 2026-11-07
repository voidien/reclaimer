package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class AssemblyCellsTest {
    /** A line of {@code length} solid cells along +z from the origin. */
    private static Predicate<BlockPos> line(int length) {
        return at -> at.getX() == 0 && at.getY() == 0 && at.getZ() >= 0 && at.getZ() < length;
    }

    @Test
    void theNeighboursAreTheSixFacesAndTwelveEdges() {
        assertEquals(18, AssemblyCells.NEIGHBOURS.size());
        assertEquals(18, new HashSet<>(AssemblyCells.NEIGHBOURS).size(), "no neighbour twice");
        assertFalse(AssemblyCells.NEIGHBOURS.contains(new BlockPos(1, 1, 1)), "a corner is not connected");
        assertTrue(AssemblyCells.NEIGHBOURS.contains(new BlockPos(1, 1, 0)), "an edge is");
    }

    @Test
    void theFillReachesEverythingConnectedUpToItsCap() {
        assertEquals(4, AssemblyCells.flood(BlockPos.ZERO, 100, line(4)).size(), "the whole line");
        Set<BlockPos> capped = AssemblyCells.flood(BlockPos.ZERO, 3, line(4));
        assertEquals(Set.of(BlockPos.ZERO, new BlockPos(0, 0, 1), new BlockPos(0, 0, 2)), capped, "the nearest three");
        assertTrue(AssemblyCells.flood(new BlockPos(5, 5, 5), 10, line(4)).isEmpty(), "nothing from air");
        assertTrue(AssemblyCells.flood(BlockPos.ZERO, 0, line(4)).isEmpty(), "a cap of none");
    }

    @Test
    void cellsTouchingOnlyAtACornerAreNotConnected() {
        Predicate<BlockPos> corner = at -> at.equals(BlockPos.ZERO) || at.equals(new BlockPos(1, 1, 1));
        assertEquals(Set.of(BlockPos.ZERO), AssemblyCells.flood(BlockPos.ZERO, 10, corner));
        Predicate<BlockPos> edge = at -> at.equals(BlockPos.ZERO) || at.equals(new BlockPos(1, 1, 0));
        assertEquals(2, AssemblyCells.flood(BlockPos.ZERO, 10, edge).size(), "an edge connects");
    }

    @Test
    void theFrontierIsWhereTheFillStoppedWithMoreBeyond() {
        Set<BlockPos> capped = AssemblyCells.flood(BlockPos.ZERO, 3, line(4));
        assertEquals(List.of(new BlockPos(0, 0, 2)), AssemblyCells.frontier(capped, line(4)));
        assertTrue(AssemblyCells.frontier(AssemblyCells.flood(BlockPos.ZERO, 100, line(4)), line(4)).isEmpty(), "a whole hull has none");
    }
}
