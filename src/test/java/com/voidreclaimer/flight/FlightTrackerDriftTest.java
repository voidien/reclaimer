package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The drift kept from a vessel's frame ({@link FlightTracker#carry}): the frame's speed while framed, the last one after it goes, for as long
 * as the body goes on at it; the body leaves it only by slowing off it by more than its top speed ({@link FlightTracker#leftDrift}).
 */
class FlightTrackerDriftTest {
    private static final Vec3 DECK = new Vec3(0, 3, 0);
    private static final double TOP = 0.5;

    @Test
    void theLastFramesSpeedCarriesOnAfterTheFrameGoesWithNoTimeLimit() {
        FlightTracker tracker = new FlightTracker();
        assertEquals(Vec3.ZERO, tracker.carry(false, Vec3.ZERO), "a body never framed is carried by nothing");
        assertEquals(DECK, tracker.carry(true, DECK));
        for (int tick = 0; tick < 1000; tick++) {
            assertEquals(DECK, tracker.carry(false, Vec3.ZERO), "the drift ran out at tick " + tick);
        }
        Vec3 slower = new Vec3(0, 1, 0);
        assertEquals(slower, tracker.carry(true, slower), "a new frame takes over");
        assertEquals(Vec3.ZERO, tracker.carry(true, Vec3.ZERO), "a frame at rest");
        assertEquals(Vec3.ZERO, tracker.carry(false, Vec3.ZERO), "leaving a frame at rest leaves no drift");
    }

    @Test
    void aClearForgetsTheDrift() {
        FlightTracker tracker = new FlightTracker();
        tracker.carry(true, DECK);
        tracker.clear();
        assertEquals(Vec3.ZERO, tracker.carry(false, Vec3.ZERO));
    }

    @Test
    void onlySlowingOffTheDriftByMoreThanTheTopSpeedLeavesIt() {
        assertTrue(FlightTracker.leftDrift(new Vec3(0, TOP, 0), DECK, TOP), "capped to its top speed");
        assertTrue(FlightTracker.leftDrift(Vec3.ZERO, DECK, TOP), "stopped dead");
        assertFalse(FlightTracker.leftDrift(DECK, DECK, TOP), "going on at it");
        assertFalse(FlightTracker.leftDrift(new Vec3(3, 0, 0), DECK, TOP), "as fast another way");
        assertFalse(FlightTracker.leftDrift(DECK.scale(2), DECK, TOP), "faster");
        assertFalse(FlightTracker.leftDrift(new Vec3(0, 2.6, 0), DECK, TOP), "slower by less than its top");
    }

    @Test
    void aBodyInAFrameOrNeverFramedNeverLeavesADrift() {
        FlightTracker never = new FlightTracker();
        never.carry(false, Vec3.ZERO);
        never.saw(Vec3.ZERO);
        never.saw(Vec3.ZERO);
        assertFalse(never.leftDrift(TOP));
        FlightTracker framed = new FlightTracker();
        framed.carry(true, DECK);
        framed.saw(Vec3.ZERO);
        framed.saw(Vec3.ZERO);
        assertFalse(framed.leftDrift(TOP), "still in its frame");
        framed.carry(false, Vec3.ZERO);
        assertTrue(framed.leftDrift(TOP), "out of its frame and still in the world");
    }
}
