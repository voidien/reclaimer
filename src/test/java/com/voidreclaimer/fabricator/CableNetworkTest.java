package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** How far a Storage Link Cable's run goes: faces only, no gaps, no repeats, and no farther than the limit. */
class CableNetworkTest {
    private static Set<BlockPos> cables(BlockPos... at) {
        return new HashSet<>(List.of(at));
    }

    private static BlockPos p(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    @Test
    void aStraightRunIsFoundFromItsFirstCable() {
        Set<BlockPos> run = cables(p(1, 0, 0), p(2, 0, 0), p(3, 0, 0), p(4, 0, 0));
        CableNetwork.Walk walk = CableNetwork.walk(List.of(p(1, 0, 0)), run::contains, 32);
        assertEquals(List.of(p(1, 0, 0), p(2, 0, 0), p(3, 0, 0), p(4, 0, 0)), walk.cables());
        assertFalse(walk.truncated());
    }

    @Test
    void aGapEndsTheRun() {
        Set<BlockPos> run = cables(p(1, 0, 0), p(2, 0, 0), p(4, 0, 0), p(5, 0, 0));
        assertEquals(List.of(p(1, 0, 0), p(2, 0, 0)), CableNetwork.walk(List.of(p(1, 0, 0)), run::contains, 32).cables());
    }

    @Test
    void aCornerTouchingOnlyAtAnEdgeDoesNotJoin() {
        Set<BlockPos> run = cables(p(1, 0, 0), p(2, 1, 0), p(3, 1, 1));
        assertEquals(List.of(p(1, 0, 0)), CableNetwork.walk(List.of(p(1, 0, 0)), run::contains, 32).cables());
    }

    @Test
    void aBranchAndABendAreBothFollowedNearestFirst() {
        Set<BlockPos> run = cables(p(1, 0, 0), p(2, 0, 0), p(3, 0, 0), p(2, 1, 0), p(2, 2, 0), p(2, 2, 1));
        CableNetwork.Walk walk = CableNetwork.walk(List.of(p(1, 0, 0)), run::contains, 32);
        assertEquals(run, new HashSet<>(walk.cables()));
        assertEquals(p(1, 0, 0), walk.cables().get(0));
        assertEquals(p(2, 0, 0), walk.cables().get(1));
        assertTrue(walk.cables().indexOf(p(3, 0, 0)) < walk.cables().indexOf(p(2, 2, 1)), "the farther cable comes after the nearer one");
    }

    @Test
    void aLoopCountsEachCableOnce() {
        Set<BlockPos> run = cables(p(0, 0, 0), p(1, 0, 0), p(1, 0, 1), p(0, 0, 1));
        CableNetwork.Walk walk = CableNetwork.walk(List.of(p(0, 0, 0)), run::contains, 32);
        assertEquals(4, walk.cables().size());
        assertEquals(run, new HashSet<>(walk.cables()));
    }

    @Test
    void eachStartIsOnlyAskedAboutOnceAndANonCableStartIsIgnored() {
        Set<BlockPos> run = cables(p(1, 0, 0), p(2, 0, 0));
        CableNetwork.Walk walk = CableNetwork.walk(List.of(p(1, 0, 0), p(1, 0, 0), p(0, 0, 0)), run::contains, 32);
        assertEquals(List.of(p(1, 0, 0), p(2, 0, 0)), walk.cables());
        assertEquals(CableNetwork.Walk.NONE, CableNetwork.walk(List.of(p(0, 0, 0)), run::contains, 32));
    }

    @Test
    void theLimitKeepsTheNearestAndSaysTheRunWentOn() {
        Set<BlockPos> run = new HashSet<>();
        for (int x = 1; x <= 10; x++) {
            run.add(p(x, 0, 0));
        }
        CableNetwork.Walk cut = CableNetwork.walk(List.of(p(1, 0, 0)), run::contains, 4);
        assertEquals(List.of(p(1, 0, 0), p(2, 0, 0), p(3, 0, 0), p(4, 0, 0)), cut.cables());
        assertTrue(cut.truncated(), "the run went on past the limit");
        CableNetwork.Walk whole = CableNetwork.walk(List.of(p(1, 0, 0)), run::contains, 10);
        assertEquals(10, whole.cables().size());
        assertFalse(whole.truncated(), "a run of exactly the limit is not cut");
    }

    @Test
    void aLimitOfNothingKeepsNothingAndSaysSo() {
        Set<BlockPos> run = cables(p(1, 0, 0));
        CableNetwork.Walk walk = CableNetwork.walk(List.of(p(1, 0, 0)), run::contains, 0);
        assertTrue(walk.cables().isEmpty());
        assertTrue(walk.truncated());
    }
}
