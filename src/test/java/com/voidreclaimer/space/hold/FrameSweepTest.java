package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FrameSweepTest {
    private static final double EPS = 1.0E-9;

    /** A box in a frame with {@code up}: {@code u} along up (as signed distance), {@code a} and {@code b} across it. */
    private static AABB box(Direction up, double u0, double u1, double a0, double a1, double b0, double b1) {
        Vec3 lo = place(up, u0, a0, b0);
        Vec3 hi = place(up, u1, a1, b1);
        return new AABB(lo, hi);
    }

    /** A point at {@code u} along up and {@code a}, {@code b} across it. */
    private static Vec3 place(Direction up, double u, double a, double b) {
        Direction.Axis[] across = acrossOf(up.getAxis());
        Vec3 point = FrameSweep.vector(up.getAxis(), u * up.getAxisDirection().getStep());
        return point.add(FrameSweep.vector(across[0], a)).add(FrameSweep.vector(across[1], b));
    }

    private static Direction.Axis[] acrossOf(Direction.Axis up) {
        return switch (up) {
            case X -> new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.Z};
            case Y -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z};
            case Z -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Y};
        };
    }

    private static double along(Direction up, Vec3 v) {
        return FrameSweep.component(v, up.getAxis()) * up.getAxisDirection().getStep();
    }

    private static Vec3 unit(Direction up) {
        return new Vec3(up.getStepX(), up.getStepY(), up.getStepZ());
    }

    @Test
    void aBodyLandsFlushOnAFloorWhicheverWayUpIs() {
        for (Direction up : Direction.values()) {
            AABB floor = box(up, -1, 0, -4, 4, -4, 4);
            AABB body = FrameSweep.bodyBox(up, place(up, 0.3, 0, 0), 0.6, 1.8);
            FrameSweep.Swept swept = FrameSweep.sweep(body, List.of(floor), unit(up).scale(-0.5), up, 0.6);
            assertEquals(-0.3, along(up, swept.move()), EPS, "falls to the floor and no further, up " + up);
            assertTrue(swept.grounded(), "stands on it, up " + up);
            AABB landed = body.move(swept.move());
            assertEquals(0.0, along(up, FrameSweep.feetOf(landed, up)), EPS, "feet on the floor, up " + up);
        }
    }

    @Test
    void nothingStopsAMoveWithNothingInTheWay() {
        for (Direction up : Direction.values()) {
            AABB body = FrameSweep.bodyBox(up, place(up, 2, 0, 0), 0.6, 1.8);
            Vec3 move = place(up, -0.4, 0.3, -0.2);
            FrameSweep.Swept swept = FrameSweep.sweep(body, List.of(), move, up, 0.6);
            assertEquals(0.0, swept.move().distanceTo(move), EPS);
            assertFalse(swept.grounded() || swept.hitUp() || swept.hitAcross());
        }
    }

    @Test
    void aFastBodyNeverGoesThroughAThinSlab() {
        for (Direction up : Direction.values()) {
            AABB slab = box(up, -0.1, 0, -4, 4, -4, 4);
            AABB body = FrameSweep.bodyBox(up, place(up, 3, 0, 0), 0.9, 0.9);
            FrameSweep.Swept swept = FrameSweep.sweep(body, List.of(slab), unit(up).scale(-20), up, 0.6);
            assertEquals(-3.0, along(up, swept.move()), EPS, "twenty blocks in one tick still stops on a tenth of a block, up " + up);
        }
    }

    @Test
    void aStandingBodyClimbsASlabButNotABlock() {
        for (Direction up : Direction.values()) {
            AABB floor = box(up, -1, 0, -4, 8, -4, 4);
            AABB slab = box(up, 0, 0.5, 1, 2, -4, 4);
            AABB body = FrameSweep.bodyBox(up, place(up, 0, 0.5, 0), 0.6, 1.8);
            Vec3 walk = place(up, -0.08, 0.4, 0);
            FrameSweep.Swept onto = FrameSweep.sweep(body, List.of(floor, slab), walk, up, 0.6);
            assertTrue(onto.stepped(), "climbs the slab, up " + up);
            assertEquals(0.5, along(up, onto.move()), EPS, "half a block up, up " + up);
            assertEquals(0.4, FrameSweep.component(onto.move(), acrossOf(up.getAxis())[0]), EPS, "and the whole way across, up " + up);

            AABB block = box(up, 0, 1, 1, 2, -4, 4);
            FrameSweep.Swept into = FrameSweep.sweep(body, List.of(floor, block), walk, up, 0.6);
            assertFalse(into.stepped(), "a full block is too high, up " + up);
            assertTrue(into.hitAcross(), "it is stopped, up " + up);
            assertEquals(0.2, FrameSweep.component(into.move(), acrossOf(up.getAxis())[0]), EPS, "at the block's face, up " + up);
        }
    }

    @Test
    void aBodyFallingPastAWallSlidesDownIt() {
        Direction up = Direction.NORTH;
        AABB wall = box(up, -10, 10, 0.5, 1.5, -4, 4);
        AABB body = FrameSweep.bodyBox(up, place(up, 5, 0, 0), 0.6, 1.8);
        FrameSweep.Swept swept = FrameSweep.sweep(body, List.of(wall), place(up, -0.5, 0.5, 0), up, 0.6);
        assertEquals(-0.5, along(up, swept.move()), EPS, "the fall goes on");
        assertTrue(swept.hitAcross() && !swept.grounded(), "the wall stops it across, not as ground");
    }

    @Test
    void aBodyResolvesBetweenAFloorAndACeiling() {
        Direction up = Direction.DOWN;
        AABB floor = box(up, -1, 0, -4, 4, -4, 4);
        AABB ceiling = box(up, 2, 3, -4, 4, -4, 4);
        AABB body = FrameSweep.bodyBox(up, place(up, 0, 0, 0), 0.6, 1.8);
        FrameSweep.Swept jump = FrameSweep.sweep(body, List.of(floor, ceiling), unit(up).scale(0.5), up, 0.6);
        assertEquals(0.2, along(up, jump.move()), EPS, "a jump stops at the ceiling");
        assertTrue(jump.hitUp() && !jump.grounded(), "hitting the ceiling is not standing");
    }

    @Test
    void aSneakingBodyStopsAtAnEdgeWhicheverWayUpIs() {
        for (Direction up : Direction.values()) {
            AABB floor = box(up, -1, 0, -1, 1, -4, 4);
            AABB body = FrameSweep.bodyBox(up, place(up, 0, 1.02, 0), 0.6, 1.8);
            Vec3 move = place(up, -0.08, 0.5, 0.3);
            Vec3 backed = FrameSweep.backOff(body, List.of(floor), move, up, 0.6, true);
            Direction.Axis[] across = acrossOf(up.getAxis());
            assertEquals(0.25, FrameSweep.component(backed, across[0]), EPS, "backs off to the last place with floor under it, up " + up);
            assertEquals(0.3, FrameSweep.component(backed, across[1]), EPS, "along the edge it moves as asked, up " + up);
            assertEquals(-0.08, along(up, backed), EPS, "the move along up is left alone, up " + up);
        }
    }

    @Test
    void aSneakingBodyAwayFromAnEdgeMovesAsAsked() {
        for (Direction up : Direction.values()) {
            AABB floor = box(up, -1, 0, -1, 1, -4, 4);
            AABB body = FrameSweep.bodyBox(up, place(up, 0, 0, 0), 0.6, 1.8);
            Vec3 move = place(up, -0.08, 0.2, -0.2);
            assertEquals(move, FrameSweep.backOff(body, List.of(floor), move, up, 0.6, true), "up " + up);
        }
    }

    @Test
    void aSneakingBodyBacksOffAnOutsideCorner() {
        for (Direction up : Direction.values()) {
            AABB floor = box(up, -1, 0, -1, 1, -1, 1);
            AABB body = FrameSweep.bodyBox(up, place(up, 0, 1.02, 1.02), 0.6, 1.8);
            Vec3 backed = FrameSweep.backOff(body, List.of(floor), place(up, 0, 0.5, 0.5), up, 0.6, true);
            Direction.Axis[] across = acrossOf(up.getAxis());
            assertEquals(0.25, FrameSweep.component(backed, across[0]), EPS, "up " + up);
            assertEquals(0.25, FrameSweep.component(backed, across[1]), EPS, "up " + up);
        }
    }

    @Test
    void aSneakingBodyBacksOffWhereOnlyTheDiagonalHangsOver() {
        for (Direction up : Direction.values()) {
            // An L of floor: each way alone still has floor under the box, the corner between them doesn't.
            List<AABB> floor = List.of(box(up, -1, 0, -4, 4, -4, 1), box(up, -1, 0, -4, 1, -4, 4));
            AABB body = FrameSweep.bodyBox(up, place(up, 0, 0.92, 0.92), 0.6, 1.8);
            Vec3 backed = FrameSweep.backOff(body, floor, place(up, 0, 0.5, 0.5), up, 0.6, true);
            Direction.Axis[] across = acrossOf(up.getAxis());
            assertEquals(0.35, FrameSweep.component(backed, across[0]), EPS, "up " + up);
            assertEquals(0.35, FrameSweep.component(backed, across[1]), EPS, "up " + up);
        }
    }

    @Test
    void aBackOffNeedsGroundUnderTheFeetAndNoMoveUp() {
        for (Direction up : Direction.values()) {
            AABB floor = box(up, -1, 0, -1, 1, -4, 4);
            Vec3 out = place(up, -0.08, 0.5, 0);
            AABB high = FrameSweep.bodyBox(up, place(up, 2.0, 1.02, 0), 0.6, 1.8);
            assertEquals(out, FrameSweep.backOff(high, List.of(floor), out, up, 0.6, false), "falling, nothing within a step, up " + up);
            AABB near = FrameSweep.bodyBox(up, place(up, 0.3, 1.02, 0), 0.6, 1.8);
            assertEquals(0.25, FrameSweep.component(FrameSweep.backOff(near, List.of(floor), out, up, 0.6, false), acrossOf(up.getAxis())[0]), EPS,
                    "the floor within a step counts as ground, up " + up);
            AABB standing = FrameSweep.bodyBox(up, place(up, 0, 1.02, 0), 0.6, 1.8);
            Vec3 jump = place(up, 0.4, 0.5, 0);
            assertEquals(jump, FrameSweep.backOff(standing, List.of(floor), jump, up, 0.6, true), "a jump goes over the edge, up " + up);
        }
    }
}
