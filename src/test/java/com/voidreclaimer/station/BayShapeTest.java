package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class BayShapeTest {
    private static final BlockPos MIN = new BlockPos(100, 64, -40);
    private static final int MAX_SIDE = 256;

    /** Frame blocks along the 12 edges of a box with its lowest corner at {@link #MIN}. */
    private static Set<BlockPos> edges(int sx, int sy, int sz) {
        Set<BlockPos> frame = new HashSet<>();
        BayShape.Box box = new BayShape.Box(MIN, MIN.offset(sx - 1, sy - 1, sz - 1));
        for (int x = 0; x < sx; x++) {
            for (int y = 0; y < sy; y++) {
                for (int z = 0; z < sz; z++) {
                    BlockPos pos = MIN.offset(x, y, z);
                    if (box.onEdge(pos)) {
                        frame.add(pos);
                    }
                }
            }
        }
        return frame;
    }

    private static BayShape.Result find(Set<BlockPos> frame, Set<BlockPos> unloaded, BlockPos bay, int maxSide) {
        return BayShape.find(pos -> unloaded.contains(pos) ? BayShape.Cell.UNKNOWN
                : frame.contains(pos) ? BayShape.Cell.FRAME : BayShape.Cell.OTHER, bay, maxSide);
    }

    /** Frame blocks along the 12 edges of a box from {@code min} to {@code max}. */
    private static Set<BlockPos> edges(BlockPos min, BlockPos max) {
        Set<BlockPos> frame = new HashSet<>();
        BayShape.Box box = new BayShape.Box(min, max);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (box.onEdge(pos)) {
                frame.add(pos.immutable());
            }
        }
        return frame;
    }

    /** As {@link #find}, with other Repair Bays at {@code bays} (not the one searching). */
    private static BayShape.Result findWithBays(Set<BlockPos> frame, Set<BlockPos> bays, BlockPos bay, BayShape.Box last, Set<BlockPos> unloaded) {
        return BayShape.find(pos -> unloaded.contains(pos) ? BayShape.Cell.UNKNOWN
                : pos.equals(bay) ? BayShape.Cell.FRAME
                : bays.contains(pos) ? BayShape.Cell.BAY
                : frame.contains(pos) ? BayShape.Cell.FRAME : BayShape.Cell.OTHER, bay, MAX_SIDE, last);
    }

    /** Two bays sharing a wall each form their own box, wherever their blocks sit on it (the default of 2026-12-18's review). */
    @Test
    void twoBaysSharingAWallEachFormTheirOwnBox() {
        BayShape.Box a = new BayShape.Box(MIN, MIN.offset(4, 4, 4));
        BayShape.Box b = new BayShape.Box(MIN.offset(4, 0, 0), MIN.offset(8, 4, 4));
        Set<BlockPos> frame = edges(a.min(), a.max());
        frame.addAll(edges(b.min(), b.max()));
        BlockPos bayA = MIN.offset(0, 2, 0);
        for (BlockPos bayB : new BlockPos[] {MIN.offset(4, 2, 0), MIN.offset(8, 2, 0)}) {
            assertEquals(a, findWithBays(frame, Set.of(bayB), bayA, null, Set.of()).box(), "A, with B's at " + bayB);
            assertEquals(b, findWithBays(frame, Set.of(bayA), bayB, null, Set.of()).box(), "B at " + bayB);
        }
    }

    @Test
    void aStrayFrameBlockOnAFaceOrALinePastACornerLeavesTheBoxClosed() {
        BayShape.Box box = new BayShape.Box(MIN, MIN.offset(4, 4, 4));
        BlockPos bay = MIN.offset(4, 2, 4);
        Set<BlockPos> stray = edges(box.min(), box.max());
        stray.add(MIN.offset(3, 2, 4));
        assertEquals(box, find(stray, Set.of(), bay, MAX_SIDE).box(), "a stray block on a face beside the bay");
        Set<BlockPos> line = edges(box.min(), box.max());
        for (int i = 1; i <= 3; i++) {
            line.add(MIN.offset(4 + i, 4, 4));
            line.add(MIN.offset(-i, 0, 0));
        }
        for (BlockPos at : new BlockPos[] {bay, MIN, MIN.offset(4, 4, 4), MIN.offset(2, 0, 0)}) {
            assertEquals(box, find(line, Set.of(), at, MAX_SIDE).box(), "lines running on past two corners, the bay at " + at);
        }
    }

    /** A gap in the box the bay formed unforms it at once, though the search would meet a cell not loaded first. */
    @Test
    void aGapInTheBoxFormedBeforeBeatsACellNotLoaded() {
        BayShape.Box box = new BayShape.Box(MIN, MIN.offset(199, 4, 4));
        Set<BlockPos> frame = edges(box.min(), box.max());
        Set<BlockPos> unloaded = new HashSet<>();
        for (BlockPos pos : frame) {
            if (pos.getX() - MIN.getX() >= 160) {
                unloaded.add(pos);
            }
        }
        assertEquals(BayShape.Problem.UNLOADED, findWithBays(frame, Set.of(), MIN, box, unloaded).problem(), "whole but partly unloaded");
        frame.remove(MIN.above(2));
        BayShape.Result result = findWithBays(frame, Set.of(), MIN, box, unloaded);
        assertEquals(BayShape.Problem.OPEN, result.problem(), "a gap two above the bay");
        assertEquals(MIN.above(2), result.at());
    }

    @Test
    void aClosedBoxFormsFromTheBayAnywhereOnItsEdges() {
        Set<BlockPos> frame = edges(5, 4, 7);
        BayShape.Box want = new BayShape.Box(MIN, MIN.offset(4, 3, 6));
        for (BlockPos bay : new BlockPos[] {MIN, MIN.offset(4, 3, 6), MIN.offset(2, 0, 0), MIN.offset(4, 2, 6), MIN.offset(0, 3, 3),
                MIN.offset(4, 0, 6), MIN.offset(0, 3, 6)}) {
            BayShape.Result result = find(frame, Set.of(), bay, MAX_SIDE);
            assertEquals(want, result.box(), "from " + bay);
            assertTrue(result.formed());
        }
        assertEquals(5, find(frame, Set.of(), MIN, MAX_SIDE).box().sizeX());
    }

    @Test
    void theSmallestAndTheLargestBoxForm() {
        assertTrue(find(edges(3, 3, 3), Set.of(), MIN, MAX_SIDE).formed(), "3 a side");
        assertTrue(find(edges(256, 3, 256), Set.of(), MIN.offset(255, 2, 100), MAX_SIDE).formed(), "256 a side");
    }

    @Test
    void anyMissingEdgeBlockLeavesItOpenAndSaysWhere() {
        Set<BlockPos> whole = edges(6, 5, 4);
        for (BlockPos gap : whole) {
            if (gap.equals(MIN)) {
                continue;
            }
            Set<BlockPos> frame = new HashSet<>(whole);
            frame.remove(gap);
            BayShape.Result result = find(frame, Set.of(), MIN, MAX_SIDE);
            assertFalse(result.formed(), "gap at " + gap);
            assertEquals(BayShape.Problem.OPEN, result.problem(), "gap at " + gap);
        }
        Set<BlockPos> frame = new HashSet<>(whole);
        frame.remove(MIN.offset(5, 4, 2));
        assertEquals(MIN.offset(5, 4, 2), find(frame, Set.of(), MIN, MAX_SIDE).at(), "the gap far from the bay is named");
    }

    @Test
    void aLoneBayALineOrAFlatRingIsOpen() {
        assertEquals(BayShape.Problem.OPEN, find(Set.of(MIN), Set.of(), MIN, MAX_SIDE).problem());
        assertEquals(BayShape.Problem.OPEN, find(edges(6, 1, 1), Set.of(), MIN, MAX_SIDE).problem());
        assertEquals(BayShape.Problem.OPEN, find(edges(6, 1, 5), Set.of(), MIN.offset(3, 0, 0), MAX_SIDE).problem());
    }

    @Test
    void aBoxUnderThreeASideIsTooSmall() {
        assertEquals(BayShape.Problem.TOO_SMALL, find(edges(2, 2, 2), Set.of(), MIN, MAX_SIDE).problem());
        assertEquals(BayShape.Problem.TOO_SMALL, find(edges(8, 2, 8), Set.of(), MIN.offset(7, 1, 7), MAX_SIDE).problem());
    }

    @Test
    void aBoxOverTheMostBlocksASideIsTooBig() {
        assertEquals(BayShape.Problem.TOO_BIG, find(edges(9, 3, 3), Set.of(), MIN, 8).problem(), "measured from the corner");
        assertEquals(BayShape.Problem.TOO_BIG, find(edges(9, 3, 3), Set.of(), MIN.offset(8, 2, 2), 8).problem(), "walked to the corner");
        assertTrue(find(edges(8, 3, 3), Set.of(), MIN.offset(8 - 1, 2, 2), 8).formed(), "the most itself forms");
    }

    @Test
    void anUnloadedEdgeIsUnknownNeverOpen() {
        Set<BlockPos> frame = edges(6, 5, 4);
        BayShape.Result result = find(frame, Set.of(MIN.offset(5, 4, 3)), MIN, MAX_SIDE);
        assertEquals(BayShape.Problem.UNLOADED, result.problem(), "an unloaded corner");
        assertNull(result.box());
        assertEquals(BayShape.Problem.UNLOADED, find(frame, Set.of(MIN.offset(5, 2, 0)), MIN, MAX_SIDE).problem(), "an unloaded edge block");
        // In the box the bay formed, a gap that is known beats a cell that is not: that box is open whatever the unloaded part holds. With
        // no box from before, the frame lines running into the unloaded cell could close another one, so it keeps its state.
        Set<BlockPos> open = new HashSet<>(frame);
        open.remove(MIN.offset(0, 4, 2));
        BayShape.Box formed = new BayShape.Box(MIN, MIN.offset(5, 4, 3));
        assertEquals(BayShape.Problem.OPEN, findWithBays(open, Set.of(), MIN, formed, Set.of(MIN.offset(5, 2, 0))).problem());
        assertEquals(BayShape.Problem.UNLOADED, find(open, Set.of(MIN.offset(5, 2, 0)), MIN, MAX_SIDE).problem());
    }

    @Test
    void aBayOffTheBoxItsFrameFindsIsOpen() {
        Set<BlockPos> frame = edges(5, 5, 5);
        // A line of frame sticking out of the box's top corner, the bay at its end.
        BlockPos bay = MIN.offset(4, 4, 4).above(3);
        for (int up = 1; up <= 3; up++) {
            frame.add(MIN.offset(4, 4, 4).above(up));
        }
        assertEquals(BayShape.Problem.OPEN, find(frame, Set.of(), bay, MAX_SIDE).problem());
    }
}
