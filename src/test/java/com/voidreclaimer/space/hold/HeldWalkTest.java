package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Walking in a ship's frame keeps vanilla's numbers, along any up. */
class HeldWalkTest {
    private static final double STONE = 0.6;
    private static final double ICE = 0.98;
    private static final double WALK = 0.1;
    private static final double AIR = 0.02;
    private static final double PULL = 0.08;

    /** Vanilla's walk input, held forward: {@code aiStep} scales the key's 1 by 0.98 before travel. */
    private static final double FORWARD = 0.98;

    /**
     * A body on the ground walking along {@code forward} for {@code ticks}; the floor stops anything along down. Returns how far it went
     * in the last tick's move, across up.
     */
    private static double walk(Vec3 up, Vec3 forward, double friction, int ticks) {
        Vec3 velocity = Vec3.ZERO;
        Vec3 wish = HeldWalk.wish(forward, up, FORWARD, 0.0);
        Vec3 moved = Vec3.ZERO;
        for (int i = 0; i < ticks; i++) {
            velocity = HeldWalk.accelerate(velocity, wish, true, friction, WALK, AIR);
            // The floor: nothing goes on along down.
            velocity = velocity.subtract(up.scale(Math.min(0.0, velocity.dot(up))));
            moved = velocity;
            velocity = HeldWalk.afterMove(velocity, up, true, friction, PULL);
        }
        return moved.subtract(up.scale(moved.dot(up))).length();
    }

    @Test
    void aWalkSettlesAtVanillasPaceAlongAnyUp() {
        // Vanilla's walk: 4.317 blocks a second, measured in game, is 0.2158 a tick; on ice its own numbers settle a little slower.
        for (Vec3 up : new Vec3[] {new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, -1), new Vec3(0, -1, 0)}) {
            Vec3 forward = HeldWalk.forward(new Vec3(0.3, 0.4, 0.8), new Vec3(0.8, 0.0, -0.3).normalize(), up, null);
            assertEquals(0.2158, walk(up, forward, STONE, 200), 0.0005, "on stone, up " + up);
            assertEquals(0.2079, walk(up, forward, ICE, 2000), 0.0005, "on ice, up " + up);
        }
    }

    /** A view turned {@code yaw} about up and pitched {@code pitch} down, on a floor whose up is +Y: its look and the top of its screen. */
    private static Vec3[] view(double yaw, double pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        Vec3 ahead = new Vec3(-Math.sin(y), 0, Math.cos(y));
        Vec3 look = ahead.scale(Math.cos(p)).add(0, -Math.sin(p), 0);
        Vec3 top = ahead.scale(Math.sin(p)).add(0, Math.cos(p), 0);
        return new Vec3[] {look, top, ahead};
    }

    private static void assertClose(Vec3 expected, Vec3 actual, String what) {
        assertTrue(actual != null && expected.distanceTo(actual) < 1.0E-9, what + ": expected " + expected + ", was " + actual);
    }

    @Test
    void onAnUprightViewTheWayIsVanillasAtAnyPitch() {
        Vec3 up = new Vec3(0, 1, 0);
        for (double yaw : new double[] {0, 37, -120, 180}) {
            for (double pitch : new double[] {-90, -60, 0, 45, 89.9, 90}) {
                Vec3[] view = view(yaw, pitch);
                assertClose(view[2], HeldWalk.forward(view[0], view[1], up, null), "yaw " + yaw + ", pitch " + pitch);
            }
        }
    }

    @Test
    void theWayToWalkLiesFlatOnTheFloor() {
        Vec3 up = new Vec3(0, 0, 1);
        Vec3 forward = HeldWalk.forward(new Vec3(0, 0.6, 0.8), new Vec3(0, 0.8, -0.6), up, null);
        assertEquals(0.0, forward.dot(up), 1.0E-9);
        assertEquals(1.0, forward.length(), 1.0E-9);
        // An upright view on a wall (rolled square to its floor): looking along the wall it walks the look. Looking out from the wall is
        // looking along its up, as at the sky from a floor, and walks toward the bottom of the screen, as vanilla does there.
        Vec3 wall = new Vec3(0, 0, -1);
        assertClose(new Vec3(1, 0, 0), HeldWalk.forward(new Vec3(1, 0, 0), new Vec3(0, 1, 0), wall, null), "along the wall");
        // Looking along the wall and half out from it, the look laid flat still leads, not the top of the screen.
        Vec3 halfOut = new Vec3(0.866, 0, -0.5);
        assertClose(new Vec3(1, 0, 0), HeldWalk.forward(halfOut, new Vec3(0, 1, 0), wall, null), "half out from the wall");
        assertClose(new Vec3(0, -1, 0), HeldWalk.forward(new Vec3(0, 0, -1), new Vec3(0, 1, 0), wall, null), "out from the wall");
        // With nothing to go by, the last way stands in; with none, there is none.
        assertClose(new Vec3(1, 0, 0), HeldWalk.forward(new Vec3(0, 0, -1), new Vec3(0, 0, -1), up, new Vec3(1, 0, 0.5)), "the last way");
        assertNull(HeldWalk.forward(new Vec3(0, 0, 1), new Vec3(0, 0, 1), up, null));
        assertEquals(Vec3.ZERO, HeldWalk.wish(null, up, 1.0, 1.0));
    }

    @Test
    void strafingLeftGoesToTheLeftOfTheWayOn() {
        // Vanilla, facing south (+Z) on the ground, has its left at +X.
        Vec3 wish = HeldWalk.wish(new Vec3(0, 0, 1), new Vec3(0, 1, 0), 0.0, 1.0);
        assertEquals(new Vec3(1, 0, 0), wish);
        // Forward and sideways at once is no faster than either.
        assertEquals(1.0, HeldWalk.wish(new Vec3(0, 0, 1), new Vec3(0, 1, 0), 1.0, 1.0).length(), 1.0E-9);
    }

    /** How high a jump of {@code power} goes along up under {@code pull}. */
    private static double jumpHeight(double pull) {
        Vec3 up = new Vec3(-1, 0, 0);
        Vec3 velocity = HeldWalk.jump(Vec3.ZERO, up, true, 0.42, null, false);
        double height = 0.0;
        double best = 0.0;
        for (int i = 0; i < 400 && height >= 0.0; i++) {
            height += velocity.dot(up);
            best = Math.max(best, height);
            velocity = HeldWalk.afterMove(velocity, up, false, STONE, pull);
        }
        return best;
    }

    @Test
    void aJumpGoesAsHighAsVanillasAndHigherUnderALighterPull() {
        // Vanilla's jump: a block and a quarter.
        assertEquals(1.2522, jumpHeight(PULL), 0.01);
        assertTrue(jumpHeight(PULL * 0.25) > 3.5, "a quarter of the pull: " + jumpHeight(PULL * 0.25));
        // Off the ground a jump does nothing; a sprinting jump pushes forward too.
        Vec3 up = new Vec3(0, 1, 0);
        assertEquals(Vec3.ZERO, HeldWalk.jump(Vec3.ZERO, up, false, 0.42, new Vec3(0, 0, 1), true));
        assertEquals(new Vec3(0, 0.42, 0.2), HeldWalk.jump(Vec3.ZERO, up, true, 0.42, new Vec3(0, 0, 1), true));
        // As vanilla's, a jump sets the speed along up, whatever it was; with no power there is no jump.
        assertEquals(0.42, HeldWalk.jump(new Vec3(0, 0.6, 0), up, true, 0.42, null, false).y, 1.0E-9);
        assertEquals(Vec3.ZERO, HeldWalk.jump(Vec3.ZERO, up, true, 0.0, null, false));
    }

    @Test
    void theTickItLeavesTheGroundSlowsAsOnTheGroundAndTheTickItLandsAsInTheAir() {
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 moving = new Vec3(0.3, 0, 0);
        // Leaving the ground: stood before the move, so the ground's friction, 0.6 times 0.91.
        assertEquals(0.3 * 0.546, HeldWalk.step(moving, Vec3.ZERO, up, true, STONE, WALK, AIR, PULL, v -> v).x, 1.0E-9);
        // Landing: in the air before the move, so the air's.
        assertEquals(0.3 * 0.91, HeldWalk.step(moving, Vec3.ZERO, up, false, STONE, WALK, AIR, PULL, v -> v).x, 1.0E-9);
        // The push goes by the same: on the ground the walk's (vanilla's 0.21600002 over stone's 0.216 cubed is a hair over one), in the
        // air the air's.
        Vec3 wish = new Vec3(1, 0, 0);
        assertEquals(WALK * 0.546, HeldWalk.step(Vec3.ZERO, wish, up, true, STONE, WALK, AIR, PULL, v -> v).x, 1.0E-7);
        assertEquals(AIR * 0.91, HeldWalk.step(Vec3.ZERO, wish, up, false, STONE, WALK, AIR, PULL, v -> v).x, 1.0E-9);
    }

    @Test
    void withNoWalkABodySlowsToAStop() {
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 velocity = new Vec3(0.3, 0, 0);
        for (int i = 0; i < 20; i++) {
            velocity = HeldWalk.afterMove(velocity, up, true, STONE, PULL);
        }
        assertTrue(Math.abs(velocity.x) < 0.001, "still sliding at " + velocity.x);
    }

    private static Vec3 unit(Direction d) {
        return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
    }

    @Test
    void onlyALadderStandingSquareToUpIsClimbed() {
        for (Direction up : Direction.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                assertEquals(facing.getAxis() != up.getAxis(), HeldWalk.climbsAlong(facing, up), "facing " + facing + ", up " + up);
            }
            assertTrue(HeldWalk.climbsAlong(null, up), "a climbable block with no facing, up " + up);
        }
        assertFalse(HeldWalk.climbsAlong(Direction.NORTH, Direction.SOUTH), "a ladder lying on the floor");
    }

    @Test
    void aClimbersSpeedIsCappedAsVanillasAlongAnyUp() {
        for (Direction up : Direction.values()) {
            Vec3 u = unit(up);
            Vec3 side = unit(up.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST);
            Vec3 climbed = HeldWalk.climb(side.scale(0.4).add(u.scale(-0.5)), u, false);
            assertEquals(0.15, climbed.dot(side), 1.0E-6, "across up capped, up " + up);
            assertEquals(-0.15, climbed.dot(u), 1.0E-6, "sliding down capped, up " + up);
            assertEquals(0.0, HeldWalk.climb(u.scale(-0.5), u, true).dot(u), 1.0E-9, "sneaking holds on, up " + up);
            assertEquals(0.42, HeldWalk.climb(u.scale(0.42), u, true).dot(u), 1.0E-9, "going up is left alone, up " + up);
            Vec3 up2 = HeldWalk.climbUp(side.scale(0.1).add(u.scale(-0.1)), u);
            assertEquals(0.2, up2.dot(u), 1.0E-9, "pushing in climbs at vanilla's speed, up " + up);
            assertEquals(0.1, up2.dot(side), 1.0E-9, "and keeps its speed across, up " + up);
        }
    }

    @Test
    void aStandingMobSlowsByGroundFrictionThenStopsUnderVanillasLeast() {
        for (Vec3 up : new Vec3[] {new Vec3(0, 1, 0), new Vec3(-1, 0, 0), new Vec3(0.3, 0.9, -0.2).normalize()}) {
            Vec3 velocity = new Vec3(0.2, -0.05, 0.13);
            Vec3 normal = up.scale(velocity.dot(up));
            // Above the stop, the friction as before, to the bit.
            assertEquals(normal.add(velocity.subtract(normal).scale(Holds.GROUND_FRICTION)), HeldWalk.groundFriction(velocity, up), "up " + up);
            int ticks = 0;
            while (velocity.subtract(up.scale(velocity.dot(up))).lengthSqr() > 0.0 && ticks < 100) {
                velocity = HeldWalk.groundFriction(velocity.subtract(up.scale(velocity.dot(up))).add(up.scale(0.07)), up);
                ticks++;
            }
            // From 0.24 blocks a tick it stops in a few ticks, not after the minute pure friction took, and keeps its speed along up.
            assertTrue(ticks <= 8, ticks + " ticks to stop along up " + up);
            assertEquals(0.07, velocity.dot(up), 1e-12, "along up " + up);
        }
        Vec3 slow = new Vec3(0.0054, 0, 0);
        assertEquals(Vec3.ZERO, HeldWalk.groundFriction(slow, new Vec3(0, 1, 0)), "0.0054 slows to 0.0029, under 0.003: it stops");
        assertTrue(HeldWalk.groundFriction(new Vec3(0.0056, 0, 0), new Vec3(0, 1, 0)).x > 0, "0.0056 slows to 0.00306, over 0.003: it goes on");
    }
}
