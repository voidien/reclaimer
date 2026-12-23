package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class JumpClearTest {
    @Test
    void theTargetComesFirstThenRingsASizeApartOutToTheReach() {
        Vec3 target = new Vec3(100, 50, -20);
        List<Vec3> spots = JumpClear.candidates(target, 20.0, 256.0);
        assertEquals(target, spots.get(0));
        assertEquals(1 + 12 * 26, spots.size(), "rings at 20, 40, ... 240");
        assertEquals(20.0, spots.get(1).distanceTo(target), 1.0e-9);
        assertEquals(240.0, spots.get(spots.size() - 1).distanceTo(target), 1.0e-9);
        for (int i = 1; i < spots.size(); i++) {
            assertTrue(spots.get(i).distanceTo(target) >= spots.get(i - 1).distanceTo(target) - 1.0e-9, "a farther spot came before a nearer one");
            assertTrue(spots.get(i).distanceTo(target) <= 256.0 + 1.0e-9);
        }
    }

    @Test
    void aSmallVesselStepsAtLeastEightBlocksAndTheStraightWaysComeFirst() {
        List<Vec3> spots = JumpClear.candidates(Vec3.ZERO, 3.0, 16.0);
        assertEquals(1 + 2 * 26, spots.size());
        Vec3 first = spots.get(1);
        assertEquals(8.0, first.length(), 1.0e-9);
        assertTrue(Math.abs(first.x) == 8.0 || Math.abs(first.y) == 8.0 || Math.abs(first.z) == 8.0, "the first try is along an axis: " + first);
    }

    @Test
    void theFarEndIsHeldAsFarAsTheChainReachesAndNoFurtherThanTheMost() {
        Vec3 middle = new Vec3(100, 0, -40);
        AABB small = new AABB(95, -5, -45, 105, 5, -35);
        assertEquals(3, JumpClear.chunksRound(small, middle, 8.0, 3, 8), "a small vessel keeps the config's own");
        assertEquals(5, JumpClear.chunksRound(small.minmax(new AABB(150, 0, -40, 156, 1, -39)), middle, 8.0, 3, 8), "56 blocks one way and 8 of margin: 4 chunks and one");
        assertEquals(5, JumpClear.chunksRound(small.minmax(new AABB(100, 0, -96, 101, 1, -90)), middle, 8.0, 3, 8), "and as much the other way along z");
        assertEquals(8, JumpClear.chunksRound(small.minmax(new AABB(900, 0, -40, 901, 1, -39)), middle, 8.0, 3, 8), "never past the most");
        assertEquals(2, JumpClear.chunksRound(small, middle, 8.0, 0, 8), "nor less than it needs, whatever the config");
    }

    @Test
    void whatReachesPastAHundredAndFourBlocksNeedsMoreThanTheMostAJumpHolds() {
        AABB hull = new AABB(-104, 0, -5, 20, 5, 5);
        assertEquals(Jumps.MOST_FAR_CHUNKS, JumpClear.chunksNeeded(hull, Vec3.ZERO, 8.0), "104 blocks and 8 of margin: 7 chunks and one that ticks");
        assertEquals(Jumps.MOST_FAR_CHUNKS + 1, JumpClear.chunksNeeded(hull.expandTowards(-0.5, 0, 0), Vec3.ZERO, 8.0));
    }

    @Test
    void noReachIsTheTargetAlone() {
        assertEquals(List.of(Vec3.ZERO), JumpClear.candidates(Vec3.ZERO, 10.0, 0.0));
    }
}
