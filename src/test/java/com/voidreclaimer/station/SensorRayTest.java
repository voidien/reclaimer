package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Vessel Sensor rangefinder's sums (the owner's answer of 2026-12-13): its direction, its reach, and where loaded chunks end. */
class SensorRayTest {
    @Test
    void aDirectionOfAnyLengthIsMadeAUnitOneAndZeroIsNone() {
        Vec3 dir = SensorRay.direction(0, 3, 4);
        assertEquals(0.0, dir.x, 1e-12);
        assertEquals(0.6, dir.y, 1e-12, "(0, 3, 4) is made (0, 0.6, 0.8)");
        assertEquals(0.8, dir.z, 1e-12);
        assertNull(SensorRay.direction(0, 0, 0), "a zero direction is none");
        assertNull(SensorRay.direction(Double.NaN, 1, 0), "a direction that is not a number is none");
    }

    @Test
    void theReachIsCutToTheRayRangeAndTheScanRange() {
        assertEquals(128.0, SensorRay.reach(null, 128, 512), "no reach given: the ray's range");
        assertEquals(40.0, SensorRay.reach(40.0, 128, 512), "a shorter reach is kept");
        assertEquals(128.0, SensorRay.reach(1000.0, 128, 512), "a longer reach is cut to the ray's range");
        assertEquals(100.0, SensorRay.reach(null, 900, 100), "the ray's range is cut to the scan's");
        assertNull(SensorRay.reach(0.0, 128, 512), "a reach of 0 is refused");
        assertNull(SensorRay.reach(-3.0, 128, 512), "a reach below 0 is refused");
    }

    @Test
    void aRayLeavesItsBlockAtTheFaceItCrosses() {
        assertEquals(0.5, SensorRay.leavesBlock(new Vec3(1, 0, 0)), 1e-12, "straight along an axis: half a block");
        Vec3 corner = SensorRay.direction(1, 1, 1);
        assertEquals(Math.sqrt(3) / 2, SensorRay.leavesBlock(corner), 1e-12, "to a corner: half the cube's diagonal");
    }

    @Test
    void theRayStopsJustShortOfAChunkThatIsNotLoaded() {
        Vec3 from = new Vec3(8, 80, 8);
        double m = SensorRay.margin(100);
        for (double reach : new double[] {1, 100, 1000, 8192}) {
            assertTrue(SensorRay.margin(reach) >= 10 * 1.0E-7 * reach, "the margin is ten times the block walk's overrun at a reach of " + reach);
        }
        Set<List<Integer>> loaded = new HashSet<>(List.of(List.of(0, 0), List.of(1, 0), List.of(2, 0)));
        BiPredicate<Integer, Integer> isLoaded = (x, z) -> loaded.contains(List.of(x, z));
        double east = SensorRay.loadedReach(from, new Vec3(1, 0, 0), 100, isLoaded);
        assertTrue(east < 40.0, "east from x 8, chunks 0 to 2 loaded: it stops short of x 48, not on it: " + east);
        assertEquals(40.0 - m, east, 1e-9, "east from x 8: the margin short of x 48");
        assertEquals(40.0 - m, SensorRay.loadedReach(from, new Vec3(1, 0, 0), 40, isLoaded), 1e-9,
                "a reach that ends right on the boundary of a chunk not loaded stops the margin short of it");
        assertEquals(30.0, SensorRay.loadedReach(from, new Vec3(1, 0, 0), 30, isLoaded), 1e-9, "within the loaded chunks: its whole reach");
        assertEquals(8.0 - m, SensorRay.loadedReach(from, new Vec3(0, 0, -1), 100, isLoaded), 1e-9,
                "north from z 8: the chunk at z -1 is not loaded");
        assertEquals(8.0 - m, SensorRay.loadedReach(from, new Vec3(-1, 0, 0), 100, isLoaded), 1e-9, "west from x 8: chunk -1 is not loaded");
        assertEquals(100.0, SensorRay.loadedReach(from, new Vec3(0, 1, 0), 100, isLoaded), 1e-9, "straight up stays in its chunk");
        assertEquals(0.0, SensorRay.loadedReach(new Vec3(-8, 80, 8), new Vec3(1, 0, 0), 100, isLoaded), 1e-9,
                "a ray that starts in a chunk not loaded goes nowhere");
        Vec3 diagonal = SensorRay.direction(1, 0, 1);
        assertEquals(8 * Math.sqrt(2) - m, SensorRay.loadedReach(from, diagonal, 100, isLoaded), 1e-9,
                "south-east from (8, 8): it stops short of the corner of chunk (1, 1), not loaded");
    }

    @Test
    void atAChunkCornerBothChunksBesideItAreTested() {
        Vec3 from = new Vec3(8, 80, 8);
        Vec3 diagonal = SensorRay.direction(1, 0, 1);
        double m = SensorRay.margin(100);
        // Every chunk on the diagonal and east of it is loaded; only (0, 1), beside the first corner, is not.
        Set<List<Integer>> loaded = new HashSet<>();
        for (int x = 0; x < 10; x++) {
            for (int z = 0; z <= x; z++) {
                loaded.add(List.of(x, z));
            }
        }
        assertEquals(8 * Math.sqrt(2) - m, SensorRay.loadedReach(from, diagonal, 100, (x, z) -> loaded.contains(List.of(x, z))), 1e-9,
                "a block walk through the corner can step into (0, 1), so the ray stops short of it");
        loaded.add(List.of(0, 1));
        loaded.remove(List.of(1, 0));
        assertEquals(8 * Math.sqrt(2) - m, SensorRay.loadedReach(from, diagonal, 100, (x, z) -> loaded.contains(List.of(x, z))), 1e-9,
                "and so can it into (1, 0)");
    }
}
