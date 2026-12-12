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
        assertEquals(Vec3.ZERO, tracker.carry(false, Vec3.ZERO, TOP), "a body never framed is carried by nothing");
        assertEquals(DECK, tracker.carry(true, DECK, TOP));
        for (int tick = 0; tick < 1000; tick++) {
            assertEquals(DECK, tracker.carry(false, Vec3.ZERO, TOP), "the drift ran out at tick " + tick);
        }
        Vec3 slower = new Vec3(0, 1, 0);
        assertEquals(slower, tracker.carry(true, slower, TOP), "a new frame takes over");
        assertEquals(Vec3.ZERO, tracker.carry(true, Vec3.ZERO, TOP), "a frame at rest");
        assertEquals(Vec3.ZERO, tracker.carry(false, Vec3.ZERO, TOP), "leaving a frame at rest leaves no drift");
    }

    @Test
    void aClearForgetsTheDrift() {
        FlightTracker tracker = new FlightTracker();
        tracker.carry(true, DECK, TOP);
        tracker.clear();
        assertEquals(Vec3.ZERO, tracker.carry(false, Vec3.ZERO, TOP));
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
        never.carry(false, Vec3.ZERO, TOP);
        never.saw(Vec3.ZERO);
        never.saw(Vec3.ZERO);
        assertFalse(never.leftDrift(TOP));
        FlightTracker framed = new FlightTracker();
        framed.carry(true, DECK, TOP);
        framed.saw(Vec3.ZERO);
        framed.saw(Vec3.ZERO);
        assertFalse(framed.leftDrift(TOP), "still in its frame");
        framed.carry(true, DECK, TOP);
        assertFalse(framed.leftDrift(TOP), "still in its frame, as it goes on");
        assertEquals(Vec3.ZERO, framed.carry(false, Vec3.ZERO, TOP), "out of its frame and still in the world: the drift ends");
    }

    @Test
    void aDriftEndsOnATickTheBodyGoesNoFasterThanItsTopInTheWorld() {
        Vec3 slowDeck = new Vec3(0, 0.75, 0);
        FlightTracker tracker = new FlightTracker();
        tracker.carry(true, slowDeck, TOP);
        tracker.saw(Vec3.ZERO);
        tracker.saw(slowDeck);
        assertEquals(slowDeck, tracker.carry(false, Vec3.ZERO, TOP), "still at the deck's speed past the frame: drifting");
        tracker.record(Vec3.ZERO, TOP, 20);
        // Its client dropped the frame and flies back at its top: in the world it goes no faster than its top, so the drift ends.
        tracker.saw(slowDeck.add(0, -TOP, 0));
        tracker.saw(slowDeck.add(0, -2 * TOP, 0));
        tracker.saw(slowDeck.add(0, -3 * TOP, 0));
        tracker.saw(slowDeck.add(0, -4 * TOP, 0));
        tracker.saw(slowDeck.add(0, -5 * TOP, 0));
        assertEquals(Vec3.ZERO, tracker.carry(false, Vec3.ZERO, TOP), "at its top speed in the world");
        assertEquals(0, tracker.size(), "the window restarts with the drift's end");
        // A body that goes on over its top in the world keeps it.
        FlightTracker fast = new FlightTracker();
        fast.carry(true, DECK, TOP);
        for (int tick = 0; tick < 5; tick++) {
            fast.saw(DECK.scale(tick));
        }
        assertEquals(DECK, fast.carry(false, Vec3.ZERO, TOP));
        assertEquals(DECK, fast.carry(false, Vec3.ZERO, TOP), "and on");
    }

    @Test
    void theCarryLineSaysAFrameADriftAndHowLongOrNothing() {
        FlightTracker tracker = new FlightTracker();
        assertEquals("  carried by: nothing (judged in the world)", tracker.carryLine());
        tracker.carry(true, DECK, TOP);
        assertEquals("  carried by: a vessel's frame, 60.0 b/s", tracker.carryLine());
        for (int tick = 0; tick < 30; tick++) {
            tracker.carry(false, Vec3.ZERO, TOP);
        }
        assertEquals("  carried by: the drift kept from a lost frame, 60.0 b/s, for 1.5 s (it ends once the body goes no faster than its top in"
                + " the world, or slows off it)", tracker.carryLine());
        tracker.carry(true, Vec3.ZERO, TOP);
        assertEquals("  carried by: a vessel's frame, at rest", tracker.carryLine());
        tracker.carry(true, DECK, TOP);
        tracker.carry(false, Vec3.ZERO, TOP);
        tracker.clear();
        assertEquals("  carried by: nothing (judged in the world)", tracker.carryLine(), "a clear forgets the drift and its time");
    }
}
