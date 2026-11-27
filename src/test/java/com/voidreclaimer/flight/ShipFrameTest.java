package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShipFrameTest {
    @Test
    void theDistanceToABoxIsFromItsNearestFace() {
        assertEquals(0.0, ShipFrame.distance(0, 10, 5, 0, 10, 5, 0, 10, 5), 1e-9, "inside");
        assertEquals(3.0, ShipFrame.distance(0, 10, 13, 0, 10, 5, 0, 10, 5), 1e-9, "past one face");
        assertEquals(5.0, ShipFrame.distance(0, 10, -3, 0, 10, 14, 0, 10, 5), 1e-9, "past a corner");
    }

    @Test
    void aBodyKeepingUpWithAShipMovesNothingInTheTrackersEyes() {
        FlightTracker tracker = new FlightTracker();
        Vec3 ship = new Vec3(0, 0, 5);
        Vec3 first = tracker.inFrame(new Vec3(1, 2, 3), ship);
        Vec3 second = tracker.inFrame(new Vec3(1, 2, 8), ship);
        assertEquals(0.0, first.distanceTo(second), 1e-9);
    }

    @Test
    void whatTheTrackerKeepsPointsBackAtTheWorld() {
        FlightTracker tracker = new FlightTracker();
        Vec3 ship = new Vec3(0, 0, 5);
        Vec3 kept = tracker.inFrame(new Vec3(1, 2, 3), ship);
        assertEquals(new Vec3(1, 2, 3), tracker.inWorld(kept));
        tracker.inFrame(new Vec3(1, 2, 8), ship);
        assertEquals(new Vec3(1, 2, 8), tracker.inWorld(kept), "a spot kept a tick ago moves on with the ship");
    }

    @Test
    void movesInBunchesAverageOutToHoldingStill() {
        FlightTracker tracker = new FlightTracker();
        Vec3 ship = new Vec3(0, 0, 1.5);
        double z = 0.0;
        for (int tick = 0; tick < 20; tick++) {
            z += tick % 2 == 0 ? 3.0 : 0.0;
            tracker.record(tracker.inFrame(new Vec3(0, 0, z), ship), 20);
        }
        assertEquals(0.0, tracker.steadySpeed(tracker.latest(), 0.2), 1e-9, "no faster than the ship");
    }

    @Test
    void aBodyMovingOffAShipIsMoving() {
        FlightTracker tracker = new FlightTracker();
        for (int tick = 0; tick < 20; tick++) {
            tracker.record(new Vec3(0, 0, tick * 0.2), 20);
        }
        assertEquals(0.19, tracker.steadySpeed(tracker.latest(), 0.05), 0.001);
    }

    @Test
    void withNoShipTheTrackerKeepsPositionsAsTheyAre() {
        FlightTracker tracker = new FlightTracker();
        assertEquals(new Vec3(1, 2, 3), tracker.inFrame(new Vec3(1, 2, 3), Vec3.ZERO));
    }

    @Test
    void theReadoutNamesTheFrameAndTheShipSableCountsTheBodyOn() {
        assertEquals("no ship's frame; Sable counts the body as on no ship", ShipFrame.describe(null, 0.0, 0.0, null));
        assertEquals("the frame of Wreck, 412.5 blocks away, going 6.0 b/s where the body is; Sable counts the body as on Wreck",
                ShipFrame.describe("Wreck", 412.5, 6.0, "Wreck"));
        assertEquals("no ship's frame; Sable counts the body as on Tug", ShipFrame.describe(null, 0.0, 0.0, "Tug"), "the range took the frame away");
    }
}
