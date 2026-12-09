package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** {@link SwarmMapping}: the mapping reach, and the ring walk that finds the nearest marks within it. */
class SwarmMappingTest {
    @Test
    void theReachIsFourHundredBlocksForEachMappingSatellite() {
        assertEquals(0, SwarmMapping.reach(0, 400.0), "no mapping satellite sees nothing");
        assertEquals(400, SwarmMapping.reach(1, 400.0));
        assertEquals(20_000, SwarmMapping.reach(50, 400.0));
        assertEquals(0, SwarmMapping.reach(50, 0.0), "none at 0 blocks a satellite");
        assertEquals(SwarmMapping.WIDEST, SwarmMapping.reach(1_000_000_000L, 400.0), "never past the map's widest");
    }

    private record Cell(double x, double z) {}

    /** The ring walk finds the same nearest cells as a look at every region, for many points, reaches and counts. */
    @Test
    void theRingWalkFindsTheNearestLikeAFullScan() {
        int region = 100;
        Random random = new Random(42L);
        Map<Long, Cell> grid = new HashMap<>();
        for (int rx = -40; rx <= 40; rx++) {
            for (int rz = -40; rz <= 40; rz++) {
                if (random.nextDouble() < 0.7) {
                    grid.put(key(rx, rz), new Cell(rx * region + random.nextDouble() * region, rz * region + random.nextDouble() * region));
                }
            }
        }
        for (int trial = 0; trial < 200; trial++) {
            double x = (random.nextDouble() - 0.5) * 2_000;
            double z = (random.nextDouble() - 0.5) * 2_000;
            int reach = random.nextInt(1_500);
            int most = 1 + random.nextInt(20);
            Comparator<Cell> byDistance = Comparator.comparingDouble(cell -> Math.hypot(cell.x() - x, cell.z() - z));
            List<Cell> all = new ArrayList<>(grid.values().stream().filter(cell -> Math.hypot(cell.x() - x, cell.z() - z) <= reach).toList());
            all.sort(byDistance);
            List<Cell> expected = all.subList(0, Math.min(most, all.size()));
            List<Cell> found = SwarmMapping.nearest(Math.floorDiv((int) Math.floor(x), region), Math.floorDiv((int) Math.floor(z), region), region, reach, most,
                    (rx, rz) -> grid.get(key(rx, rz)), cell -> Math.hypot(cell.x() - x, cell.z() - z));
            assertEquals(expected, found, "at (" + x + ", " + z + ") reach " + reach + ", most " + most);
        }
    }

    private static long key(int rx, int rz) {
        return ((long) rx << 32) ^ (rz & 0xFFFFFFFFL);
    }
}
