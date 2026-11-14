package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Whether a body's path between two ticks crosses a black hole's edge (black holes Phase 2), for a small one: edge 8, its middle at 0. */
class BlackHoleEdgeTest {
    private static final double EDGE = 8.0;

    @Test
    void aPathThatEndsInsideCrosses() {
        assertTrue(BlackHoleEdge.crosses(new Vec3(0, 0, 9), new Vec3(0, 0, 7.9), Vec3.ZERO, EDGE));
    }

    @Test
    void onTheEdgeIsInside() {
        assertTrue(BlackHoleEdge.crosses(new Vec3(0, 0, 9), new Vec3(0, 0, EDGE), Vec3.ZERO, EDGE));
    }

    @Test
    void standingStillInsideCrosses() {
        Vec3 inside = new Vec3(3, -2, 1);
        assertTrue(BlackHoleEdge.crosses(inside, inside, Vec3.ZERO, EDGE));
    }

    @Test
    void aPathThatPassesThroughCrossesThoughBothEndsAreOutside() {
        // Both ends 9.4 blocks out, the middle of the path 5 blocks out: a fast body would skip the edge between two ticks.
        assertTrue(BlackHoleEdge.crosses(new Vec3(-8, 0, 5), new Vec3(8, 0, 5), Vec3.ZERO, EDGE));
    }

    @Test
    void aPathThatPassesOutsideDoesNot() {
        assertFalse(BlackHoleEdge.crosses(new Vec3(-8, 0, 8.1), new Vec3(8, 0, 8.1), Vec3.ZERO, EDGE));
    }

    @Test
    void aPathPointedAtTheMiddleThatStopsShortDoesNot() {
        // The line through the path crosses the edge, but the path ends before it gets there.
        assertFalse(BlackHoleEdge.crosses(new Vec3(0, 0, 20), new Vec3(0, 0, 8.5), Vec3.ZERO, EDGE));
        assertFalse(BlackHoleEdge.crosses(new Vec3(0, 0, 8.5), new Vec3(0, 0, 20), Vec3.ZERO, EDGE));
    }

    @Test
    void itWorksAwayFromTheOrigin() {
        Vec3 centre = new Vec3(41_000.5, 120, -63_000.25);
        assertTrue(BlackHoleEdge.crosses(centre.add(-6, 0, 7), centre.add(6, 0, 7), centre, EDGE));
        assertFalse(BlackHoleEdge.crosses(centre.add(-6, 0, 8.5), centre.add(6, 0, 8.5), centre, EDGE));
    }
}
