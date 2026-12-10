package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** What a world station's carriers reach past its own blocks: faces only, the cap, its truncation, and each place asked about once. */
class CarrierWalkTest {
    private static BlockPos p(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    /** A line of carriers from x = 1 to x = {@code last} along y = z = 0. */
    private static Set<BlockPos> line(int last) {
        Set<BlockPos> line = new java.util.HashSet<>();
        for (int x = 1; x <= last; x++) {
            line.add(p(x, 0, 0));
        }
        return line;
    }

    @Test
    void aLineFromTheStationIsWalkedAndWhatItsEndTouchesIsReached() {
        Set<BlockPos> carriers = line(4);
        CarrierWalk.Walk walk = CarrierWalk.walk(Set.of(p(0, 0, 0)), carriers::contains, 32);
        assertEquals(List.of(p(1, 0, 0), p(2, 0, 0), p(3, 0, 0), p(4, 0, 0)), walk.carriers());
        assertTrue(walk.touched().contains(p(5, 0, 0)), "the machine at the line's end is not reached: " + walk.touched());
        assertFalse(walk.touched().contains(p(0, 0, 0)), "the station's own block is counted as reached");
        assertFalse(walk.truncated());
    }

    @Test
    void aCarrierTouchingOnlyAtAnEdgeIsNotWalked() {
        Set<BlockPos> carriers = Set.of(p(1, 0, 0), p(2, 1, 0));
        assertEquals(List.of(p(1, 0, 0)), CarrierWalk.walk(Set.of(p(0, 0, 0)), carriers::contains, 32).carriers());
    }

    @Test
    void noCarrierBesideTheStationWalksNothing() {
        assertEquals(CarrierWalk.Walk.NONE, CarrierWalk.walk(Set.of(p(0, 0, 0)), at -> false, 32));
    }

    @Test
    void theCapStopsTheWalkAndSaysSo() {
        Set<BlockPos> carriers = line(10);
        CarrierWalk.Walk walk = CarrierWalk.walk(Set.of(p(0, 0, 0)), carriers::contains, 3);
        assertEquals(List.of(p(1, 0, 0), p(2, 0, 0), p(3, 0, 0)), walk.carriers());
        assertTrue(walk.truncated(), "a walk cut at the cap does not say so");
        assertFalse(walk.touched().contains(p(11, 0, 0)), "the walk reached past the cap: " + walk.touched());
        assertFalse(walk.touched().contains(p(4, 0, 0)), "a carrier past the cap is counted as a block reached");
    }

    @Test
    void aWalkExactlyAtTheCapIsNotTruncated() {
        Set<BlockPos> carriers = line(3);
        assertFalse(CarrierWalk.walk(Set.of(p(0, 0, 0)), carriers::contains, 3).truncated());
    }

    @Test
    void aLoopIsWalkedOnceAndEveryPlaceIsAskedOnce() {
        // A ring of carriers round the station's block at the centre: each joins two others, so a walk that revisited would go round.
        Set<BlockPos> ring = Set.of(p(1, 0, 0), p(1, 0, 1), p(0, 0, 1), p(-1, 0, 1), p(-1, 0, 0), p(-1, 0, -1), p(0, 0, -1), p(1, 0, -1));
        Map<BlockPos, Integer> asks = new HashMap<>();
        CarrierWalk.Walk walk = CarrierWalk.walk(Set.of(p(0, 0, 0)), at -> {
            asks.merge(at, 1, Integer::sum);
            return ring.contains(at);
        }, 32);
        assertEquals(8, walk.carriers().size());
        assertEquals(8, Set.copyOf(walk.carriers()).size(), "a carrier was walked twice: " + walk.carriers());
        asks.forEach((at, count) -> assertEquals(1, count, at + " was asked about " + count + " times"));
    }

    @Test
    void aPlaceTwoCarriersTouchIsAskedOnceAndReachedOnce() {
        // An L of carriers: (1, 0, 1) touches both (1, 0, 0) and (2, 0, 1), and carries nothing.
        Set<BlockPos> carriers = Set.of(p(1, 0, 0), p(2, 0, 0), p(2, 0, 1));
        Map<BlockPos, Integer> asks = new HashMap<>();
        CarrierWalk.Walk walk = CarrierWalk.walk(Set.of(p(0, 0, 0)), at -> {
            asks.merge(at, 1, Integer::sum);
            return carriers.contains(at);
        }, 32);
        assertTrue(walk.touched().contains(p(1, 0, 1)), "the place both carriers touch is not reached: " + walk.touched());
        assertEquals(1, asks.get(p(1, 0, 1)), "the place both carriers touch was asked about more than once");
    }

    @Test
    void theStationsOwnCarrierReachesWhatItTouchesOutsideTheStation() {
        // The station's fill stopped at its cap with a carrier at its edge: the chest beside that carrier is reached.
        Set<BlockPos> station = Set.of(p(0, 0, 0), p(1, 0, 0));
        CarrierWalk.Walk walk = CarrierWalk.walk(station, Set.of(p(1, 0, 0))::contains, 32);
        assertTrue(walk.carriers().isEmpty());
        assertTrue(walk.touched().contains(p(2, 0, 0)), "what the station's own carrier touches is not reached: " + walk.touched());
        assertFalse(walk.touched().contains(p(-1, 0, 0)), "a block beside a station block that carries nothing is reached");
    }

    @Test
    void aJoinAcrossAGapIsWalkedAndWhatItsEndTouchesIsReached() {
        Map<BlockPos, List<BlockPos>> joins = Map.of(p(0, 0, 0), List.of(p(6, 0, 0)));
        CarrierWalk.Walk walk = CarrierWalk.walk(Set.of(p(0, 0, 0)), at -> false, at -> joins.getOrDefault(at, List.of()), 32);
        assertEquals(List.of(p(6, 0, 0)), walk.carriers());
        assertTrue(walk.touched().contains(p(7, 0, 0)), "the machine beside the join's far end is not reached: " + walk.touched());
        assertFalse(walk.touched().contains(p(3, 0, 0)), "a place in the gap is reached");
    }

    @Test
    void joinsFromAJoinedPlaceAndItsCarriersAreFollowed() {
        Set<BlockPos> carriers = Set.of(p(11, 0, 0));
        Map<BlockPos, List<BlockPos>> joins = Map.of(p(0, 0, 0), List.of(p(10, 0, 0)), p(11, 0, 0), List.of(p(20, 0, 0)), p(20, 0, 0), List.of(p(0, 0, 0)));
        CarrierWalk.Walk walk = CarrierWalk.walk(Set.of(p(0, 0, 0)), carriers::contains, at -> joins.getOrDefault(at, List.of()), 32);
        assertEquals(List.of(p(10, 0, 0), p(11, 0, 0), p(20, 0, 0)), walk.carriers());
        assertTrue(walk.touched().contains(p(21, 0, 0)), "the end of the second join is not reached: " + walk.touched());
    }

    @Test
    void aJoinPastTheCapIsLeftOutAndSaysSo() {
        Map<BlockPos, List<BlockPos>> joins = Map.of(p(0, 0, 0), List.of(p(5, 0, 0), p(9, 0, 0)));
        CarrierWalk.Walk walk = CarrierWalk.walk(Set.of(p(0, 0, 0)), at -> false, at -> joins.getOrDefault(at, List.of()), 1);
        assertEquals(List.of(p(5, 0, 0)), walk.carriers());
        assertTrue(walk.truncated(), "a join cut at the cap does not say so");
    }
}
