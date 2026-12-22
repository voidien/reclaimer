package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SeatReachTest {
    private static final double REACH = SeatReach.USE_DISTANCE;

    /** A body of the usual size: 0.6 wide, 1.8 tall, standing at the origin. */
    private static final AABB PLAYER = new AABB(-0.3, 0.0, -0.3, 0.3, 1.8, 0.3);
    /** A leviathan: scale 8, so 4.8 wide and 14.4 tall, standing at the origin. */
    private static final AABB LEVIATHAN = new AABB(-2.4, 0.0, -2.4, 2.4, 14.4, 2.4);

    @Test
    void aSeatAtATallBodysEyesIsInReachOfItsBox() {
        Vec3 atTheEyes = new Vec3(3.5, 13.0, 0.5);
        double fromTheFeet = Math.sqrt(atTheEyes.lengthSqr());
        assertTrue(fromTheFeet > REACH, "the test needs a seat past the feet's reach: " + fromTheFeet);
        assertTrue(SeatReach.inReach(LEVIATHAN, atTheEyes, REACH));
    }

    @Test
    void aSeatPastTheBoxesReachIsStillOut() {
        assertFalse(SeatReach.inReach(LEVIATHAN, new Vec3(2.4 + REACH + 0.5, 13.0, 0.0), REACH));
        assertFalse(SeatReach.inReach(LEVIATHAN, new Vec3(0.0, 14.4 + REACH + 0.5, 0.0), REACH));
    }

    @Test
    void theEdgeOfTheReachIsInAndJustPastItIsOut() {
        assertTrue(SeatReach.inReach(PLAYER, new Vec3(0.3 + REACH, 0.9, 0.0), REACH));
        assertFalse(SeatReach.inReach(PLAYER, new Vec3(0.3 + REACH + 0.01, 0.9, 0.0), REACH));
    }

    @Test
    void aSeatInsideTheBoxIsNoDistanceAway() {
        assertEquals(0.0, SeatReach.distanceSqr(LEVIATHAN, new Vec3(0.0, 13.0, 0.0)), 0.0);
    }

    @Test
    void theDistanceIsTheStraightLineToTheNearestCorner() {
        // 3 along x past the box, 4 up past it: 5 blocks, whatever the rest of the box does.
        assertEquals(25.0, SeatReach.distanceSqr(PLAYER, new Vec3(0.3 + 3.0, 1.8 + 4.0, 0.0)), 1.0E-9);
    }

    @Test
    void aBodyOfTheUsualSizeLosesNothing() {
        // Its feet are inside its box, so the box is never further from a seat than the feet are.
        Vec3 feet = new Vec3(0.0, 0.0, 0.0);
        for (double x = -10.0; x <= 10.0; x += 0.7) {
            for (double y = -4.0; y <= 10.0; y += 0.9) {
                Vec3 seat = new Vec3(x, y, 2.3);
                if (feet.distanceToSqr(seat) <= REACH * REACH) {
                    assertTrue(SeatReach.inReach(PLAYER, seat, REACH), "a seat in reach of the feet was out of reach of the box: " + seat);
                }
            }
        }
    }
}
