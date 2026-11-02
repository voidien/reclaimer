package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class RelicShapeTest {
    private static final int[] LENGTHS = {10, 14, 20, 30, 60, 120};
    private static final int SEEDS = 25;

    private static long count(List<RelicShape.Cell> cells, String part) {
        return cells.stream().filter(cell -> cell.part().equals(part)).count();
    }

    private static void eachBuilt(RelicShape shape, java.util.function.BiConsumer<List<RelicShape.Cell>, Integer> check) {
        for (int length : LENGTHS) {
            for (long seed = 0; seed < SEEDS; seed++) {
                check.accept(shape.build(RandomSource.create(seed), length), length);
            }
        }
    }

    @Test
    void theSameRandomBuildsTheSameWreck() {
        assertEquals(new ShipHull().build(RandomSource.create(4L), 30), new ShipHull().build(RandomSource.create(4L), 30));
        assertEquals(new MindArray().build(RandomSource.create(4L), 30), new MindArray().build(RandomSource.create(4L), 30));
    }

    @Test
    void aShipHasItsParts() {
        eachBuilt(new ShipHull(), (cells, length) -> {
            assertEquals(1L, count(cells, RelicShape.CORE));
            assertTrue(count(cells, RelicShape.LOCKER) >= 1, "no locker at length " + length);
            assertTrue(count(cells, RelicShape.SEAT) >= 1, "no seat at length " + length);
            assertTrue(count(cells, RelicShape.HULL) > length, "too little hull at length " + length);
        });
    }

    @Test
    void aShipIsAboutAsLongAsAsked() {
        eachBuilt(new ShipHull(), (cells, length) -> {
            int reach = cells.stream().mapToInt(cell -> Math.abs(cell.at().getZ())).max().orElse(0);
            assertTrue(reach >= length / 2 && reach <= length / 2 + 3, "reaches " + reach + " at length " + length);
        });
    }

    @Test
    void aShipIsHollow() {
        eachBuilt(new ShipHull(), (cells, length) -> {
            Set<BlockPos> solid = new HashSet<>();
            cells.forEach(cell -> solid.add(cell.at()));
            if (length >= 20) {
                assertFalse(solid.contains(new BlockPos(0, 1, 2)), "solid inside at length " + length);
            }
        });
    }

    @Test
    void aMindHasItsParts() {
        eachBuilt(new MindArray(), (cells, length) -> {
            assertEquals(1L, count(cells, RelicShape.CORE));
            assertTrue(cells.stream().anyMatch(cell -> cell.part().equals(RelicShape.CORE) && cell.at().equals(BlockPos.ZERO)));
            assertTrue(count(cells, RelicShape.LOCKER) >= 1, "no locker at length " + length);
            assertTrue(count(cells, RelicShape.ARRAY) >= 4, "no dishes at length " + length);
        });
    }

    @Test
    void noWreckReachesOutOfItsRegion() {
        for (RelicShape shape : List.of(new ShipHull(), new MindArray())) {
            eachBuilt(shape, (cells, length) -> {
                int reach = cells.stream().mapToInt(cell -> Math.max(Math.abs(cell.at().getX()), Math.max(Math.abs(cell.at().getY()), Math.abs(cell.at().getZ())))).max().orElse(0);
                assertTrue(reach <= 190, "reaches " + reach + " at length " + length);
            });
        }
    }

    @Test
    void noCellIsListedTwice() {
        eachBuilt(new ShipHull(), (cells, length) -> assertEquals(cells.size(), cells.stream().map(RelicShape.Cell::at).distinct().count()));
        eachBuilt(new MindArray(), (cells, length) -> assertEquals(cells.size(), cells.stream().map(RelicShape.Cell::at).distinct().count()));
    }
}
