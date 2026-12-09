package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** Where a wreck's heavy parts stand: inside it, on its floor, the same for the same seed. */
class HeavyPartsTest {
    private static List<RelicShape.Cell> hull(long seed) {
        return new ShipHull().build(RandomSource.create(seed), 40);
    }

    @Test
    void theSameSeedGivesTheSameSpots() {
        assertEquals(HeavyParts.spots(hull(7), 3, RandomSource.create(1)), HeavyParts.spots(hull(7), 3, RandomSource.create(1)));
    }

    /** The wreck's random picks the spots: one hull, built once, gets its parts in other places for other wrecks' randoms. */
    @Test
    void anotherRandomPicksOtherSpots() {
        List<RelicShape.Cell> cells = hull(13);
        Set<List<BlockPos>> seen = new HashSet<>();
        for (long seed = 0; seed < 8; seed++) {
            seen.add(HeavyParts.spots(cells, 2, RandomSource.create(seed)));
        }
        assertTrue(seen.size() > 1, "every random put the parts in the same spots: " + seen);
    }

    @Test
    void aSpotIsEmptyOnTheFloorAndUnderTheRoof() {
        List<RelicShape.Cell> cells = hull(11);
        Set<BlockPos> taken = new HashSet<>();
        cells.forEach(cell -> taken.add(cell.at()));
        List<BlockPos> spots = HeavyParts.spots(cells, 3, RandomSource.create(5));
        assertEquals(3, spots.size());
        assertEquals(3, new HashSet<>(spots).size(), "two parts in one spot");
        for (BlockPos spot : spots) {
            assertTrue(!taken.contains(spot), spot + " is a hull block");
            assertTrue(cells.stream().anyMatch(cell -> cell.at().equals(spot.below()) && (RelicShape.HULL.equals(cell.part()) || RelicShape.TRIM.equals(cell.part()))),
                    spot + " stands on nothing");
            boolean roofed = false;
            for (int up = 1; up <= HeavyParts.ROOF_REACH; up++) {
                roofed |= taken.contains(spot.above(up));
            }
            assertTrue(roofed, spot + " is out on the hull's back");
        }
    }

    /** A design without heavy parts draws nothing from the wreck's random, so it is built as it was before heavy parts. */
    @Test
    void noPartsDrawNothingFromTheWrecksRandom() {
        RandomSource used = RandomSource.create(9);
        HeavyParts.spots(hull(9), 0, used);
        assertEquals(RandomSource.create(9).nextLong(), used.nextLong(), "spots drew from the wreck's random with no parts to place");
    }

    @Test
    void noneAskedNoneGivenAndNeverMoreThanThereIsRoomFor() {
        assertTrue(HeavyParts.spots(hull(3), 0, RandomSource.create(1)).isEmpty());
        List<RelicShape.Cell> slab = List.of(new RelicShape.Cell(BlockPos.ZERO, RelicShape.HULL), new RelicShape.Cell(new BlockPos(0, 2, 0), RelicShape.HULL));
        assertEquals(List.of(new BlockPos(0, 1, 0)), HeavyParts.spots(slab, 3, RandomSource.create(1)));
    }
}
