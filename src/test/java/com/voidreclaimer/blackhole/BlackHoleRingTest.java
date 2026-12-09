package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The broken ring round a black hole (blackhole-ring): which holes have one, its pieces, and that every chunk agrees on it. */
class BlackHoleRingTest {
    private static final long SEED = 8_675_309L;
    private static final double X = 40_123.5;
    private static final double Y = 70.5;
    private static final double Z = -18_250.5;
    private static final double EDGE = 24.0;

    private static BlackHoleRing.Ring ring(int regionX, int regionZ, double share) {
        return BlackHoleRing.of(SEED, regionX, regionZ, X, Y, Z, EDGE, share);
    }

    @Test
    void aboutTheShareOfHolesHaveARing() {
        int rings = 0;
        for (int region = 0; region < 2_000; region++) {
            rings += ring(region, -region, 0.5) != null ? 1 : 0;
        }
        assertTrue(rings > 900 && rings < 1_100, rings + " of 2000 holes have a ring at a share of a half");
        for (int region = 0; region < 200; region++) {
            assertNull(ring(region, 3, 0.0), "a ring at a share of 0");
            assertNotNull(ring(region, 3, 1.0), "no ring at a share of 1");
        }
    }

    @Test
    void theSameHoleGivesTheSameRing() {
        assertEquals(ring(4, 9, 1.0), ring(4, 9, 1.0));
        assertTrue(!ring(4, 9, 1.0).equals(ring(5, 9, 1.0)), "two holes gave the same ring");
    }

    @Test
    void aRingIsBrokenIntoPiecesWithGapsAndOneCore() {
        for (int region = 0; region < 300; region++) {
            BlackHoleRing.Ring ring = ring(region, 7, 1.0);
            List<BlackHoleRing.Piece> pieces = ring.pieces();
            assertTrue(pieces.size() >= BlackHoleRing.FEWEST && pieces.size() <= BlackHoleRing.MOST, pieces.size() + " pieces");
            assertEquals(1, pieces.stream().filter(BlackHoleRing.Piece::core).count(), "cores among the pieces");
            assertEquals(BlackHoleRing.RADIUS * EDGE, ring.radius(), 1e-9);
            double slot = 2 * Math.PI / pieces.size();
            for (int i = 0; i < pieces.size(); i++) {
                BlackHoleRing.Piece piece = pieces.get(i);
                assertTrue(piece.to() > piece.from(), "a piece runs backward");
                assertTrue(piece.to() - piece.from() <= slot * (1 - BlackHoleRing.GAP) + 1e-9, "piece " + i + " fills its gap");
                if (i > 0) {
                    assertTrue(piece.from() - pieces.get(i - 1).to() >= slot * BlackHoleRing.GAP - 1e-9, "pieces " + (i - 1) + " and " + i + " touch");
                }
            }
            assertTrue(pieces.get(pieces.size() - 1).to() - pieces.get(0).from() < 2 * Math.PI, "the ring wraps onto its first piece");
        }
    }

    @Test
    void theRingLiesOnItsLineWithOneCoreAndOneLocker() {
        BlackHoleRing.Ring ring = ring(2, 2, 1.0);
        List<BlackHoleRing.Cell> cells = BlackHoleRing.cells(ring, Integer.MIN_VALUE / 2, Integer.MIN_VALUE / 2, Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2);
        assertTrue(cells.size() > 200, "only " + cells.size() + " blocks");
        for (BlackHoleRing.Cell cell : cells) {
            double out = Math.hypot(cell.x() + 0.5 - X, cell.z() + 0.5 - Z);
            assertTrue(Math.abs(out - ring.radius()) <= BlackHoleRing.HALF_WIDTH + 1.5, cell + " lies " + out + " out, not on the ring at " + ring.radius());
            assertTrue(cell.y() == 70 || cell.y() == 71, cell + " is off the ring's two layers");
        }
        assertEquals(1, cells.stream().filter(cell -> cell.part().equals(RelicShape.CORE)).count(), "cores");
        assertEquals(1, cells.stream().filter(cell -> cell.part().equals(RelicShape.LOCKER)).count(), "lockers");
        assertTrue(cells.stream().filter(cell -> cell.part().equals(RelicShape.ARRAY)).count() > 50, "no row of arrays on top");
        Set<List<Integer>> where = new HashSet<>();
        for (BlackHoleRing.Cell cell : cells) {
            assertTrue(where.add(List.of(cell.x(), cell.y(), cell.z())), "two blocks at " + cell);
        }
    }

    /** Every chunk makes its own share: the chunks' shares together are the whole ring, and a chunk with a share is never skipped. */
    @Test
    void theChunksAgreeOnTheRing() {
        for (int region : new int[] {1, 2, 3}) {
            BlackHoleRing.Ring ring = BlackHoleRing.of(SEED, region, 0, X, Y, Z, 64.0, 1.0);
            Set<BlackHoleRing.Cell> whole = new HashSet<>(BlackHoleRing.cells(ring, Integer.MIN_VALUE / 2, Integer.MIN_VALUE / 2, Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2));
            Set<BlackHoleRing.Cell> chunks = new HashSet<>();
            int reach = (int) ring.radius() + 20;
            int fromX = Math.floorDiv((int) X - reach, 16);
            int fromZ = Math.floorDiv((int) Z - reach, 16);
            for (int cx = fromX; cx <= Math.floorDiv((int) X + reach, 16); cx++) {
                for (int cz = fromZ; cz <= Math.floorDiv((int) Z + reach, 16); cz++) {
                    List<BlackHoleRing.Cell> share = BlackHoleRing.cells(ring, cx * 16, cz * 16, cx * 16 + 15, cz * 16 + 15);
                    if (!share.isEmpty()) {
                        assertTrue(ring.reaches(cx * 16, cz * 16, cx * 16 + 15, cz * 16 + 15), "chunk " + cx + ", " + cz + " has a share but is skipped");
                    }
                    chunks.addAll(share);
                }
            }
            assertEquals(whole, chunks, "the chunks' shares differ from the whole ring");
            assertTrue(!ring.reaches((int) X - 8, (int) Z - 8, (int) X + 7, (int) Z + 7), "the chunk at the hole's middle is not skipped");
        }
    }
}
