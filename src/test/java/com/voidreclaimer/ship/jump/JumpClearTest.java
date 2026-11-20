package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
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
    void noReachIsTheTargetAlone() {
        assertEquals(List.of(Vec3.ZERO), JumpClear.candidates(Vec3.ZERO, 10.0, 0.0));
    }
}
