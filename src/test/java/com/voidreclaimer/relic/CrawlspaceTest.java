package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** A crawlspace: a hole in the floor, a shaft and a tunnel one block high to a cache, cut out of solid wreck, the same for the same seed. */
class CrawlspaceTest {
    private static List<RelicShape.Cell> hull(long seed, int length) {
        return new ShipHull().build(RandomSource.create(seed), length);
    }

    @Test
    void everyHullFromThirtyEightLongHasRoomForOne() {
        for (long seed = 0; seed < 40; seed++) {
            for (int length : new int[] {38, 50, 62}) {
                assertNotNull(Crawlspace.cut(hull(seed, length), RandomSource.create(seed)), "no crawlspace in a hull " + length + " long, seed " + seed);
            }
        }
    }

    @Test
    void theTunnelIsOneBlockHighWithSolidWreckRoundIt() {
        List<RelicShape.Cell> cells = hull(3, 30);
        Crawlspace.Cut cut = Crawlspace.cut(cells, RandomSource.create(9));
        assertNotNull(cut);
        Set<BlockPos> left = new HashSet<>();
        cut.cells().forEach(cell -> left.add(cell.at()));
        assertEquals(2 + Crawlspace.RUN, cut.path().size());
        for (BlockPos open : cut.path()) {
            assertTrue(!left.contains(open), open + " is still a block");
        }
        assertTrue(!left.contains(cut.cache()), "the cache's spot is still a block");
        // Along the tunnel (past the shaft), the blocks over and under every step stay: one block high.
        for (BlockPos step : cut.path().subList(2, cut.path().size())) {
            assertTrue(left.contains(step.above()) && left.contains(step.below()), "the tunnel opens up or down at " + step);
        }
        BlockPos last = cut.path().get(cut.path().size() - 1);
        assertEquals(1, last.distManhattan(cut.cache()), "the cache isn't at the tunnel's end");
        assertEquals(cells.size() - cut.path().size() - 1, cut.cells().size(), "it took more than the crawlspace");
    }

    @Test
    void theSameSeedCutsTheSameCrawlspace() {
        assertEquals(Crawlspace.cut(hull(5, 40), RandomSource.create(2)), Crawlspace.cut(hull(5, 40), RandomSource.create(2)));
    }

    @Test
    void aWreckWithNoSolidGroundHasNone() {
        List<RelicShape.Cell> thin = List.of(new RelicShape.Cell(BlockPos.ZERO, RelicShape.HULL), new RelicShape.Cell(new BlockPos(0, 3, 0), RelicShape.HULL));
        assertNull(Crawlspace.cut(thin, RandomSource.create(1)));
    }
}
