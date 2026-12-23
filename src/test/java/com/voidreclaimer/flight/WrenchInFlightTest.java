package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.flight.FlightTracker.Moved;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** When a flying body is still enough for its wrench to pick a block up ({@link WrenchInFlight#still}), in blocks a tick. */
class WrenchInFlightTest {
    /** 40 blocks a second. */
    private static final Vec3 SHIP = new Vec3(2, 0, 0);
    /** What a tick of a Mk I thruster adds to a starter Drone, 1 of mass: 0.03 blocks a tick. */
    private static final double DRONE_THRUST = 0.03;

    private static Moved at(Vec3 speed) {
        return new Moved(speed, speed);
    }

    private static Moved down(double perSecond) {
        return at(new Vec3(0, -perSecond / 20.0, 0));
    }

    private static boolean still(Moved now, Vec3 against) {
        return WrenchInFlight.still(now, down(9), 40, against);
    }

    @Test
    void aBodyIsStillAtABlockASecondAndNotOverIt() {
        assertTrue(still(down(0.99), Vec3.ZERO));
        assertFalse(still(down(1.01), Vec3.ZERO));
    }

    /** The thrust-down key alone carries a Drone past still in two ticks, so a hovering hand has the ticks after it too, and no longer. */
    @Test
    void aBodyThatHoveredAsTheKeyWentDownHasHalfASecond() {
        assertTrue(DRONE_THRUST * 2 > ServerFlightHandler.HOLDING_BY_A_SHIP, "a Drone is still nearly still two ticks into its press");
        for (int held = 1; held <= 10; held++) {
            assertTrue(WrenchInFlight.still(at(new Vec3(0, -DRONE_THRUST * held, 0)), Moved.NONE, held, Vec3.ZERO), "refused " + held + " ticks after the key");
        }
        assertFalse(WrenchInFlight.still(at(new Vec3(0, -DRONE_THRUST * 11, 0)), Moved.NONE, 11, Vec3.ZERO));
        assertFalse(WrenchInFlight.still(down(6), down(5), 1, Vec3.ZERO), "a body that sank as the key went down");
        assertFalse(WrenchInFlight.still(down(6), Moved.NONE, 0, Vec3.ZERO), "a body whose key is not down has no such ticks");
    }

    @Test
    void stillIsMeasuredAgainstTheVesselNotTheWorld() {
        assertTrue(still(at(SHIP), SHIP), "a body beside a moving ship");
        assertTrue(WrenchInFlight.still(at(SHIP.add(0, -0.3, 0)), at(SHIP), 5, SHIP), "one that pressed the key there");
        assertFalse(WrenchInFlight.still(Moved.NONE, Moved.NONE, 5, SHIP), "a body the ship flies past");
        Vec3 slow = new Vec3(0.04, 0, 0);
        assertTrue(still(at(slow), slow) && still(Moved.NONE, slow), "a vessel no faster than nearly still");
    }

    /** A tenth of the ship's speed is let by along its way, where a late move shows, and none of it across. */
    @Test
    void theLeaveBesideAFastShipIsAlongItsWayOnly() {
        assertTrue(still(at(SHIP.scale(0.9)), SHIP) && still(at(SHIP.scale(1.1)), SHIP), "a tenth behind or ahead");
        assertFalse(still(at(SHIP.scale(0.87)), SHIP), "2.6 blocks a tick in twenty behind");
        assertTrue(still(at(SHIP.add(0, -0.049, 0)), SHIP));
        assertFalse(still(at(SHIP.add(0, -0.1, 0)), SHIP), "sinking past at 2 blocks a second, beside a ship at 40");
    }

    /** Beside a ship at 40 blocks a second, the tick a move comes late, and the one it comes two at once. */
    @Test
    void oneMoveLateBesideAFastShipIsStillStill() {
        FlightTracker tracker = new FlightTracker();
        for (int tick = 0; tick <= 30; tick++) {
            tracker.saw(SHIP.scale(tick));
        }
        tracker.saw(SHIP.scale(30));
        assertTrue(tracker.motion().distanceTo(SHIP) > 0.4, "the last few ticks alone read " + tracker.motion());
        assertTrue(still(tracker.moved(SHIP.scale(30)), SHIP), "a move late: " + tracker.moved(SHIP.scale(30)));
        tracker.saw(SHIP.scale(32));
        assertTrue(still(tracker.moved(SHIP.scale(32)), SHIP), "and caught up: " + tracker.moved(SHIP.scale(32)));
    }

    /** A client that stalled while its body sank sends its moves, the key and the click at once: no tick has seen them move yet. */
    @Test
    void aStalledClientsBodyIsNotStill() {
        FlightTracker tracker = new FlightTracker();
        for (int tick = 0; tick < 6; tick++) {
            tracker.thrustDown(false, Vec3.ZERO);
            tracker.saw(Vec3.ZERO);
        }
        Vec3 now = new Vec3(0, -1.5, 0);
        assertFalse(WrenchInFlight.still(tracker.moved(now), tracker.atDown(), tracker.downTicks(), Vec3.ZERO), "clicked with its moves: " + tracker.moved(now));
        tracker.thrustDown(true, now);
        tracker.saw(now);
        assertFalse(WrenchInFlight.still(tracker.moved(now), tracker.atDown(), tracker.downTicks(), Vec3.ZERO), "clicked a tick later: " + tracker.atDown());
    }

    /** The speed kept is the one the body had as the key went down, for as long as it stays down. */
    @Test
    void theTrackerKeepsTheSpeedFromThePress() {
        FlightTracker tracker = new FlightTracker();
        double y = 0;
        for (int tick = 0; tick < 6; tick++) {
            tracker.thrustDown(false, Vec3.ZERO);
            tracker.saw(Vec3.ZERO);
        }
        for (int held = 1; held <= 8; held++) {
            y -= DRONE_THRUST * held;
            tracker.thrustDown(true, new Vec3(0, y, 0));
            tracker.saw(new Vec3(0, y, 0));
            assertEquals(held, tracker.downTicks());
            assertEquals(-DRONE_THRUST / 4, tracker.atDown().lately().y, 1.0E-9);
        }
        tracker.thrustDown(false, new Vec3(0, y, 0));
        assertEquals(0, tracker.downTicks());
        tracker.thrustDown(true, new Vec3(0, y, 0));
        assertTrue(tracker.atDown().lately().y < -0.1, "pressed again while sinking it kept " + tracker.atDown());
    }
}
