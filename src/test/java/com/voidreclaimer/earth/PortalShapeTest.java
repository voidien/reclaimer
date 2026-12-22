package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PortalShapeTest {
    private static final BlockPos ORIGIN = new BlockPos(100, 64, -40);

    /** A frame ring around a width x height interior whose bottom-left interior block is {@link #ORIGIN}. */
    private static Set<BlockPos> ring(Direction.Axis axis, int width, int height) {
        Direction along = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Set<BlockPos> frame = new HashSet<>();
        for (int across = -1; across <= width; across++) {
            for (int up = -1; up <= height; up++) {
                boolean interior = across >= 0 && across < width && up >= 0 && up < height;
                boolean corner = (across == -1 || across == width) && (up == -1 || up == height);
                if (!interior && !corner) {
                    frame.add(ORIGIN.relative(along, across).above(up));
                }
            }
        }
        return frame;
    }

    private static Optional<PortalShape.Rect> find(Set<BlockPos> frame, Set<BlockPos> solid, BlockPos start, Direction.Axis axis) {
        return PortalShape.find(frame::contains, pos -> !frame.contains(pos) && !solid.contains(pos), start, axis);
    }

    private static PortalShape.Problem problem(Set<BlockPos> frame, Set<BlockPos> solid, BlockPos clicked) {
        return PortalShape.problemAround(frame::contains, pos -> !frame.contains(pos) && !solid.contains(pos), clicked);
    }

    private static Optional<BlockPos> blocker(Set<BlockPos> frame, Set<BlockPos> solid, BlockPos clicked) {
        return PortalShape.blockerAround(frame::contains, pos -> !frame.contains(pos) && !solid.contains(pos), clicked);
    }

    @Test
    void aBlockedFrameNamesTheLowestBlockInside() {
        BlockPos bar = ORIGIN.below().east(2);
        Set<BlockPos> ring = ring(Direction.Axis.X, 6, 6);
        BlockPos low = ORIGIN.east(3).above(1);
        assertEquals(Optional.of(low), blocker(ring, Set.of(ORIGIN.east(1).above(4), low), bar), "two stones inside");
        assertEquals(Optional.of(low), blocker(ring, Set.of(low, ORIGIN.east(3).above(2).south()), ORIGIN.above(6)), "a stone beside the ring, clicked at the top");
        assertEquals(Optional.empty(), blocker(ring, Set.of(), bar), "nothing inside");
        Set<BlockPos> gap = ring(Direction.Axis.X, 6, 6);
        gap.remove(ORIGIN.west().above(2));
        assertEquals(Optional.empty(), blocker(gap, Set.of(low), bar), "a ring with a gap");
    }

    @Test
    void aFrameThatDoesNotLightSaysWhy() {
        BlockPos bar = ORIGIN.below().east(2);
        Set<BlockPos> gap = ring(Direction.Axis.X, 6, 6);
        gap.remove(ORIGIN.west().above(2));
        assertEquals(PortalShape.Problem.OPEN, problem(gap, Set.of(), bar), "a gap in the side");
        Set<BlockPos> stoneInTheRing = ring(Direction.Axis.X, 6, 6);
        stoneInTheRing.remove(ORIGIN.above(6).east(3));
        assertEquals(PortalShape.Problem.OPEN, problem(stoneInTheRing, Set.of(ORIGIN.above(6).east(3)), bar), "a stone in the top bar");
        assertEquals(PortalShape.Problem.BLOCKED, problem(ring(Direction.Axis.X, 6, 6), Set.of(ORIGIN.east(3).above(3)), bar), "a stone in the middle");
        assertEquals(PortalShape.Problem.BLOCKED, problem(ring(Direction.Axis.X, 6, 6), Set.of(ORIGIN.east(2)), bar), "a stone on the clicked block");
        assertEquals(PortalShape.Problem.TOO_SMALL, problem(ring(Direction.Axis.X, 2, 5), Set.of(), ORIGIN.below()), "too narrow");
        assertEquals(PortalShape.Problem.TOO_SMALL, problem(ring(Direction.Axis.X, 5, 2), Set.of(), ORIGIN.below().east()), "too low");
        assertEquals(PortalShape.Problem.TOO_BIG, problem(ring(Direction.Axis.X, 40, 4), Set.of(), ORIGIN.below()), "too wide, clicked at one end");
        assertEquals(PortalShape.Problem.TOO_BIG, problem(ring(Direction.Axis.Z, 4, 40), Set.of(), ORIGIN.below().south()), "too tall");
        assertEquals(PortalShape.Problem.OPEN, problem(Set.of(ORIGIN), Set.of(), ORIGIN), "one frame block alone");
    }

    @Test
    void findAroundFindsTheFrameFromItsRing() {
        Set<BlockPos> frame = ring(Direction.Axis.X, 6, 6);
        for (BlockPos clicked : new BlockPos[] {ORIGIN.below().east(2), ORIGIN.west().above(3), ORIGIN.above(6).east(5)}) {
            PortalShape.Rect rect = PortalShape.findAround(frame::contains, pos -> !frame.contains(pos), clicked).orElseThrow();
            assertEquals(ORIGIN, rect.bottomLeft(), clicked.toString());
        }
    }

    /** A rectangle holds its own panes, every one of them, and nothing of its frame, beside it or in front of it. */
    @Test
    void aRectangleContainsItsPanesAndNothingElse() {
        for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
            PortalShape.Rect rect = new PortalShape.Rect(ORIGIN, axis, 4, 3);
            Direction along = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
            Direction off = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
            int[] count = {0};
            rect.forEach(pane -> {
                assertTrue(rect.contains(pane), axis + ": its own pane " + pane);
                count[0]++;
            });
            assertEquals(12, count[0]);
            for (BlockPos outside : new BlockPos[] {ORIGIN.relative(along, -1), ORIGIN.relative(along, 4), ORIGIN.below(), ORIGIN.above(3),
                    ORIGIN.relative(off, 1), ORIGIN.relative(off, -1), ORIGIN.relative(along, 2).above(1).relative(off, 1)}) {
                assertTrue(!rect.contains(outside), axis + ": not its pane " + outside);
            }
        }
    }

    @Test
    void findsAShipSizedFrameFromAnyInteriorBlock() {
        Set<BlockPos> frame = ring(Direction.Axis.X, 12, 6);
        for (BlockPos start : new BlockPos[] {ORIGIN, ORIGIN.east(5).above(3), ORIGIN.east(11).above(5)}) {
            PortalShape.Rect rect = find(frame, Set.of(), start, Direction.Axis.X).orElseThrow();
            assertEquals(ORIGIN, rect.bottomLeft());
            assertEquals(12, rect.width());
            assertEquals(6, rect.height());
        }
    }

    @Test
    void findsAFrameAlongZ() {
        Set<BlockPos> frame = ring(Direction.Axis.Z, 4, 5);
        PortalShape.Rect rect = find(frame, Set.of(), ORIGIN.south(2).above(), Direction.Axis.Z).orElseThrow();
        assertEquals(ORIGIN, rect.bottomLeft());
        assertEquals(4, rect.width());
        assertEquals(5, rect.height());
    }

    @Test
    void wrongAxisFindsNothing() {
        assertTrue(find(ring(Direction.Axis.X, 6, 6), Set.of(), ORIGIN.east(2).above(2), Direction.Axis.Z).isEmpty());
    }

    @Test
    void aMissingFrameBlockMeansNoPortal() {
        for (BlockPos missing : new BlockPos[] {ORIGIN.below().east(4), ORIGIN.above(6).east(4), ORIGIN.west().above(2), ORIGIN.east(6).above(3)}) {
            Set<BlockPos> frame = ring(Direction.Axis.X, 6, 6);
            assertTrue(frame.remove(missing), missing.toString());
            assertTrue(find(frame, Set.of(), ORIGIN.east(2).above(2), Direction.Axis.X).isEmpty(), "gap at " + missing);
        }
    }

    @Test
    void anObstructionInsideMeansNoPortal() {
        Set<BlockPos> frame = ring(Direction.Axis.X, 6, 6);
        assertTrue(find(frame, Set.of(ORIGIN.east(3).above(3)), ORIGIN.east(2).above(2), Direction.Axis.X).isEmpty());
    }

    @Test
    void sizeLimitsApply() {
        assertTrue(find(ring(Direction.Axis.X, 2, 5), Set.of(), ORIGIN.above(), Direction.Axis.X).isEmpty(), "too narrow");
        assertTrue(find(ring(Direction.Axis.X, 5, 2), Set.of(), ORIGIN.east(), Direction.Axis.X).isEmpty(), "too low");
        assertTrue(find(ring(Direction.Axis.X, PortalShape.LIT_MIN_SIZE, PortalShape.LIT_MIN_SIZE), Set.of(), ORIGIN, Direction.Axis.X).isPresent());
        assertTrue(find(ring(Direction.Axis.X, PortalShape.MAX_SIZE, PortalShape.MAX_SIZE), Set.of(), ORIGIN, Direction.Axis.X).isPresent());
        assertTrue(find(ring(Direction.Axis.X, PortalShape.MAX_SIZE + 1, 5), Set.of(), ORIGIN, Direction.Axis.X).isEmpty(), "too wide");
        assertTrue(find(ring(Direction.Axis.X, 5, PortalShape.MAX_SIZE + 1), Set.of(), ORIGIN, Direction.Axis.X).isEmpty(), "too tall");
    }

    /** A ring lights at 3 wide and 5 high inside, no smaller, and the Igniter says a smaller one is too small (row n1221b-portal-ring-width). */
    @Test
    void aRingLightsOnlyAtThreeWideAndFiveHigh() {
        assertTrue(PortalShape.lightable(new PortalShape.Rect(ORIGIN, Direction.Axis.X, 3, 5)), "3 wide, 5 high");
        assertFalse(PortalShape.lightable(new PortalShape.Rect(ORIGIN, Direction.Axis.X, 3, 4)), "4 high");
        assertFalse(PortalShape.lightable(new PortalShape.Rect(ORIGIN, Direction.Axis.X, 2, 5)), "2 wide");
        assertEquals(PortalShape.Problem.TOO_SMALL, problem(ring(Direction.Axis.X, 3, 4), Set.of(), ORIGIN.below().east()), "a 3 by 4 ring");
        assertEquals(PortalShape.Problem.TOO_SMALL, problem(ring(Direction.Axis.X, 3, 3), Set.of(), ORIGIN.below().east()), "the old least, 3 by 3");
        assertNotEquals(PortalShape.Problem.TOO_SMALL, problem(ring(Direction.Axis.X, 3, 5), Set.of(), ORIGIN.below().east()), "a 3 by 5 ring");
    }

    /** A ring lit at 3 by 3 before the least grew is still found, so its portal keeps working (row n1221b-portal-old-rings). */
    @Test
    void aLitRingUnderTheLeastIsStillFound() {
        Set<BlockPos> frame = ring(Direction.Axis.X, 3, 3);
        assertTrue(find(frame, Set.of(), ORIGIN.east().above(), Direction.Axis.X).isPresent(), "from a pane");
        assertTrue(PortalShape.findAround(frame::contains, pos -> !frame.contains(pos), ORIGIN.below().east()).isPresent(), "from its ring");
    }

    @Test
    void openSkyAboveIsNotAFrame() {
        Set<BlockPos> frame = ring(Direction.Axis.X, 5, 5);
        frame.removeIf(pos -> pos.getY() > ORIGIN.getY() + 4);
        assertTrue(find(frame, Set.of(), ORIGIN.east(), Direction.Axis.X).isEmpty());
    }

    @Test
    void centerBottomAndNormalFollowTheAxis() {
        PortalShape.Rect x = new PortalShape.Rect(new BlockPos(10, 65, 20), Direction.Axis.X, 12, 6);
        assertEquals(new Vec3(16, 65, 20.5), x.centerBottom());
        assertEquals(Direction.SOUTH, x.normal(1));
        assertEquals(Direction.NORTH, x.normal(-1));
        PortalShape.Rect z = new PortalShape.Rect(new BlockPos(10, 65, 20), Direction.Axis.Z, 4, 6);
        assertEquals(new Vec3(10.5, 65, 22), z.centerBottom());
        assertEquals(Direction.EAST, z.normal(1));
        assertEquals(Direction.WEST, z.normal(-1));
    }

    @Test
    void travelSignFollowsMovementAcrossThePlaneOnly() {
        PortalShape.Rect x = new PortalShape.Rect(BlockPos.ZERO, Direction.Axis.X, 5, 5);
        assertEquals(1, x.travelSign(new Vec3(0, 0, 0.5)));
        assertEquals(-1, x.travelSign(new Vec3(0, 0, -0.5)));
        assertEquals(1, x.travelSign(new Vec3(-3, 0, 0)), "movement along the plane says nothing");
        assertEquals(1, x.travelSign(Vec3.ZERO), "standing still defaults to the positive side");
        PortalShape.Rect z = new PortalShape.Rect(BlockPos.ZERO, Direction.Axis.Z, 5, 5);
        assertEquals(-1, z.travelSign(new Vec3(-0.5, 0, 0)));
    }
}
