package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The speed limit near vessels' sums ({@link SpeedLimit}): thrust stops at the limit from the frame, and a faster body is braked to it. */
class SpeedLimitTest {
    private static final double LIMIT = 0.2;
    private static final double BRAKE = 0.03;

    @Test
    void thrustStopsAtTheLimitAndKeepsItsDirection() {
        Vec3 after = new Vec3(0.0, 0.0, 0.25);
        Vec3 held = SpeedLimit.heldRelative(new Vec3(0.0, 0.0, 0.19), after, LIMIT, BRAKE);
        assertEquals(LIMIT, held.length(), 1e-12, "thrust took the body past the limit");
        assertEquals(0.0, held.x, 1e-12);
        assertTrue(held.z > 0.0, "the direction went");
    }

    @Test
    void underTheLimitNothingChanges() {
        Vec3 after = new Vec3(0.1, 0.0, 0.15);
        assertEquals(after, SpeedLimit.heldRelative(new Vec3(0.1, 0.0, 0.1), after, LIMIT, BRAKE));
    }

    @Test
    void aBodyArrivingFasterLosesOneBrakeATickDownToTheLimit() {
        Vec3 before = new Vec3(0.5, 0.0, 0.0);
        Vec3 held = SpeedLimit.heldRelative(before, before, LIMIT, BRAKE);
        assertEquals(0.5 - BRAKE, held.length(), 1e-12, "not braked at the dampener's rate");
        Vec3 near = new Vec3(LIMIT + 0.01, 0.0, 0.0);
        assertEquals(LIMIT, SpeedLimit.heldRelative(near, near, LIMIT, BRAKE).length(), 1e-12, "braked past the limit");
    }

    @Test
    void aBodyAlreadyBrakingFasterIsLeftToIt() {
        Vec3 before = new Vec3(0.5, 0.0, 0.0);
        Vec3 dampened = new Vec3(0.4, 0.0, 0.0);
        assertEquals(dampened, SpeedLimit.heldRelative(before, dampened, LIMIT, BRAKE));
    }

    @Test
    void theLimitIsMeasuredFromTheFrame() {
        Vec3 frame = new Vec3(0.3, 0.0, 0.0);
        Vec3 before = frame;
        Vec3 after = frame.add(0.0, 0.0, 0.25);
        Vec3 held = SpeedLimit.held(before, after, frame, LIMIT, BRAKE);
        assertEquals(LIMIT, held.subtract(frame).length(), 1e-12, "not held from the frame");
        assertTrue(held.length() > LIMIT, "the frame's own speed was taken off");
        Vec3 riding = frame.add(0.0, 0.0, 0.1);
        assertEquals(riding, SpeedLimit.held(frame, riding, frame, LIMIT, BRAKE), "a body slow in a fast frame was held");
    }

    @Test
    void aLimitOfZeroHoldsNothing() {
        Vec3 after = new Vec3(1.0, 0.0, 0.0);
        assertEquals(after, SpeedLimit.heldRelative(Vec3.ZERO, after, 0.0, BRAKE));
        assertFalse(SpeedLimit.holds(after, Vec3.ZERO, 0.0));
    }

    @Test
    void itHoldsOnlyPastTheLimit() {
        assertTrue(SpeedLimit.holds(new Vec3(0.0, 0.0, 0.21), Vec3.ZERO, LIMIT));
        assertFalse(SpeedLimit.holds(new Vec3(0.0, 0.0, 0.19), Vec3.ZERO, LIMIT));
        assertFalse(SpeedLimit.holds(new Vec3(0.5, 0.0, 0.1), new Vec3(0.5, 0.0, 0.0), LIMIT), "measured in the world, not from the frame");
    }

    @Test
    void insideCountsTheMargin() {
        assertTrue(SpeedLimit.inside(0.0, 2.0));
        assertTrue(SpeedLimit.inside(2.0, 2.0));
        assertFalse(SpeedLimit.inside(2.1, 2.0));
    }

    @Test
    void theReasonNamesWhatDecides() {
        assertTrue(SpeedLimit.reason(0.0, "Deck", false, 0.0, 2.0).contains("interiorSpeedLimit is 0"));
        assertTrue(SpeedLimit.reason(4.0, null, false, 0.0, 2.0).contains("no vessel's frame"));
        assertTrue(SpeedLimit.reason(4.0, "void_reclaimer:drifting_rock", true, 0.0, 2.0).contains("is a rock"));
        assertTrue(SpeedLimit.reason(4.0, "Deck", false, 5.25, 2.0).contains("5.3 blocks outside the bounds of Deck"));
        String applies = SpeedLimit.reason(4.0, "Deck", false, 1.0, 2.0);
        assertTrue(applies.startsWith("applies") && applies.contains("4.0 b/s"), applies);
    }
}
