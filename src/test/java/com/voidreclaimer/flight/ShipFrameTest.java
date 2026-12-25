package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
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

    private static final java.util.UUID DECK = new java.util.UUID(1L, 1L);
    private static final java.util.UUID OTHER = new java.util.UUID(2L, 2L);

    @Test
    void aCarriedGuestKeepsTheVesselsFrameUntilTheyFirstSteer() {
        // n1212b-q-rejoin-dampener-frame: Sable tracks the guest to nothing, yet their dampener holds them to the vessel they were carried with.
        assertEquals(DECK, ShipFrame.held(null, DECK, DECK), "the carried vessel's frame");
        assertEquals(DECK, ShipFrame.held(null, null, DECK), "the carried vessel even with no ship last");
        assertEquals(DECK, ShipFrame.carriedAfter(false, DECK, false), "kept while they do not steer");
    }

    @Test
    void theFirstSteerKeepsTheCarriedVesselAsTheShipLastOn() {
        // n1212c-q-carried-deck-after-steer: a guest set down off the deck who steers back aboard keeps the vessel; the range rule ends it.
        UUID first = ShipFrame.held(null, null, DECK);
        assertEquals(DECK, first, "the first steer's tick: still the carried vessel");
        assertEquals(null, ShipFrame.carriedAfter(false, DECK, true), "the carry itself ends at the first steer");
        UUID next = ShipFrame.held(null, first, null);
        assertEquals(DECK, next, "every tick after: the ship last on, steering or not, for the range check to keep or end");
        assertEquals(OTHER, ShipFrame.held(OTHER, DECK, DECK), "Sable's own tracking comes first");
        assertEquals(null, ShipFrame.carriedAfter(true, DECK, false), "and lets the carried vessel go");
    }

    @Test
    void aSteerInTheCoastKeepsCoastingWhileTheFrameIsTheCarriedVessel() {
        // The client's copy of a vessel glides for two seconds after the carry: a steer then must not read its poses.
        assertTrue(ShipFrame.coasts(30, DECK, DECK), "mid-coast, on the vessel it is for");
        assertFalse(ShipFrame.coasts(0, DECK, DECK), "the coast is over");
        assertFalse(ShipFrame.coasts(30, DECK, OTHER), "another ship's frame does not coast on this vessel's speed");
        assertFalse(ShipFrame.coasts(30, DECK, null), "no frame, no coast");
        assertFalse(ShipFrame.coasts(30, null, DECK), "no carry, no coast");
    }

    @Test
    void aCarriedFrameCoastsForItsFirstThreeSecondsThenReadsTheVessel() {
        // A client's copy of a vessel moved in one step glides for about two seconds: the frame coasts on the hull's speed until then.
        // Counted down a tick at a time, not read off the game clock, which a client's time packet can set back past the carry.
        int left = ShipFrame.SETTLE_TICKS;
        int coasted = 0;
        while (ShipFrame.settling(left) && coasted <= ShipFrame.SETTLE_TICKS) {
            left = ShipFrame.nextCoast(left);
            coasted++;
        }
        assertEquals(ShipFrame.SETTLE_TICKS, coasted, "it coasts for exactly its ticks, from the carry on");
        assertEquals(false, ShipFrame.settling(left), "from then on, the vessel's own poses");
        assertEquals(0, ShipFrame.nextCoast(0), "and the count stays at nothing");
    }

    @Test
    void sableTrackingTheGuestToTheCoastingVesselLeavesTheCoastGoing() {
        // carried-frame-tracked-early: Sable taking up the guest on the vessel inside the coast must not read the jump's speeds at once.
        assertTrue(ShipFrame.trackedInCoast(30, DECK, DECK, true), "tracked to the coasting vessel mid-coast: it keeps coasting");
        assertTrue(ShipFrame.trackedInCoast(ShipFrame.SETTLE_TICKS, DECK, DECK, true), "from the carry's first tick");
        assertFalse(ShipFrame.trackedInCoast(0, DECK, DECK, true), "after the coast, tracking ends the carry as before");
        assertFalse(ShipFrame.trackedInCoast(30, DECK, OTHER, true), "tracked to another ship: that ship's frame, at once");
        assertFalse(ShipFrame.trackedInCoast(30, DECK, null, true), "not tracked: nothing to leave");
        assertFalse(ShipFrame.trackedInCoast(30, null, DECK, true), "no coast: tracking holds as ever");
        assertFalse(ShipFrame.trackedInCoast(30, DECK, DECK, false), "a Helm seat or a hold on the vessel ends the coast at once, as before");
    }

    @Test
    void aGuestTrackedToAnotherShipMidCoastDoesNotResumeTheStaleCoastBackOnTheVessel() {
        // Carried onto DECK, tracked to OTHER mid-coast, then back on DECK: the coast is over, and the frame reads the hull.
        int left = ShipFrame.SETTLE_TICKS;
        for (int i = 0; i < 20; i++) {
            boolean tracked = !ShipFrame.trackedInCoast(left, DECK, DECK, true);
            left = ShipFrame.coastAfterAboard(left, tracked);
            assertTrue(ShipFrame.coasts(left, DECK, DECK), "tracked to the vessel itself, tick " + i + ": still coasting");
            left = ShipFrame.nextCoast(left);
        }
        boolean onOther = !ShipFrame.trackedInCoast(left, DECK, OTHER, true);
        assertTrue(onOther, "tracking to another ship counts at once");
        left = ShipFrame.coastAfterAboard(left, onOther);
        assertEquals(0, left, "and ends the coast");
        boolean backOnDeck = !ShipFrame.trackedInCoast(left, DECK, DECK, true);
        assertTrue(backOnDeck, "back on the vessel, the tracking counts: the coast is over");
        assertFalse(ShipFrame.coasts(ShipFrame.coastAfterAboard(left, backOnDeck), DECK, DECK), "no stale coast resumes on the carry's old speed");
        assertEquals(17, ShipFrame.coastAfterAboard(17, false), "not counted aboard: the coast keeps its ticks");
    }

    /** The black hole's pull at {@code at} for one server tick, round a hole at the origin: the innermost deck's, 9.1 b/s² at 28 blocks. */
    private static Vec3 innermostPull(Vec3 at) {
        double d = at.length();
        return at.scale(-INNERMOST_PULL * 28.0 * 28.0 / (d * d * d));
    }

    private static final double INNERMOST_PULL = 9.1 / 400.0;

    @Test
    void aCoastOnASlowServerKeepsPaceWithTheHullAndTheBodyWithIt() {
        // The LAN look of rejoin-drift-cause: after the catch-up the server ran 12 ticks to the client's 18, and a coast counted in the
        // client's ticks ran 6 of the hull's ticks ahead of it round the innermost deck, 4.8 blocks, and turned its speed 2.5 b/s off.
        Vec3 middle = new Vec3(28.0, 0.0, 0.0);
        Vec3 hull = new Vec3(0.0, 0.0, Math.sqrt(INNERMOST_PULL * 28.0));
        Vec3 serverMiddle = middle;
        Vec3 serverHull = hull;
        for (int tick = 0; tick < 12; tick++) {
            serverHull = serverHull.add(innermostPull(serverMiddle));
            serverMiddle = serverMiddle.add(serverHull);
        }
        Vec3 coast = hull;
        Vec3 coastMiddle = middle;
        Vec3 body = middle.add(0.0, 0.5, 0.0);
        for (int tick = 0; tick < 18; tick++) {
            ShipFrame.CoastStep step = ShipFrame.coastStep(coast, coastMiddle, innermostPull(coastMiddle), false, 12.0 / 18.0);
            coast = step.coast();
            coastMiddle = step.middle();
            // A dampened body goes at the frame's speed, and is carried by the server's ticks past one on top.
            body = body.add(coast).add(step.carry());
        }
        assertTrue(coastMiddle.distanceTo(serverMiddle) < 0.1, "the coast's middle is where the hull is: " + coastMiddle + " vs " + serverMiddle);
        assertTrue(coast.distanceTo(serverHull) * 20.0 < 0.1, "at the hull's speed: " + coast + " vs " + serverHull);
        assertTrue(body.subtract(coastMiddle).distanceTo(new Vec3(0.0, 0.5, 0.0)) < 1.0e-9, "and the body keeps its place on it: " + body.subtract(coastMiddle));
    }

    @Test
    void aCoastAtTheServersOwnPaceIsCarriedNothing() {
        ShipFrame.CoastStep step = ShipFrame.coastStep(new Vec3(0.5, 0, 0), new Vec3(28, 0, 0), new Vec3(-0.02, 0, 0), false, 1.0);
        assertEquals(new Vec3(0.48, 0, 0), step.coast());
        assertEquals(new Vec3(28.48, 0, 0), step.middle());
        assertEquals(Vec3.ZERO, step.carry());
        assertEquals(null, ShipFrame.coastStep(new Vec3(0.5, 0, 0), null, Vec3.ZERO, false, 1.0).middle(), "no middle named, none kept");
    }

    @Test
    void aStallJustAfterTheKickIsCaughtUpWhole() {
        // The LAN look's second try: the client stalled 0.42 s just after the kick, and its copy of the hull came back 9 server ticks on in
        // two of its ticks. A coast that caught up only part of that stayed 5 ticks behind for good, its speed 2.2 b/s off the hull's.
        Vec3 middle = new Vec3(28.0, 0.0, 0.0);
        Vec3 hull = new Vec3(0.0, 0.0, Math.sqrt(INNERMOST_PULL * 28.0));
        Vec3 serverMiddle = middle.add(hull);
        Vec3 serverHull = hull;
        for (int tick = 0; tick < 9; tick++) {
            serverHull = serverHull.add(innermostPull(serverMiddle));
            serverMiddle = serverMiddle.add(serverHull);
        }
        // The kick's own tick, its copy then 4 server ticks on, and the next, 5 more.
        ShipFrame.CoastStep first = ShipFrame.coastStep(hull, middle, innermostPull(middle), true, 5.0);
        ShipFrame.CoastStep second = ShipFrame.coastStep(first.coast(), first.middle(), innermostPull(first.middle()), false, 5.0);
        assertTrue(second.coast().distanceTo(serverHull) * 20.0 < 0.3, "at the hull's speed 9 ticks on: " + second.coast().scale(20) + " vs " + serverHull.scale(20));
        assertTrue(second.middle().distanceTo(serverMiddle) < 0.5, "and where it is: " + second.middle() + " vs " + serverMiddle);
        assertEquals(hull, ShipFrame.coastStep(hull, middle, innermostPull(middle), true, 1.0).coast(), "the carry's own tick on the server: its speed as carried");
    }

    @Test
    void aClientsCoastKeepsPaceWithItsCopyOfTheHull() {
        Vec3 coast = new Vec3(0.0, 0.0, -0.78);
        Vec3 middle = new Vec3(28.0, 0.0, 0.0);
        assertEquals(1.0, ShipFrame.paceTo(coast, middle, middle.add(coast)), 1.0e-9, "a copy a tick on: a tick");
        assertEquals(7.0, ShipFrame.paceTo(coast, middle, middle.add(coast.scale(7)).add(0.4, 0, 0)), 1.0e-9,
                "a copy 7 ticks on round the deck's curve, back from a stall: 7");
        assertEquals(0.0, ShipFrame.paceTo(coast, middle, middle), 1.0e-9, "a copy that did not move on: none");
        assertEquals(1.0, ShipFrame.paceTo(coast, middle, middle.add(-24.0, 0.5, 28.9)), "a copy still where it was before the carry: a tick");
        assertEquals(1.0, ShipFrame.paceTo(coast, middle, null), "no copy loaded: a tick");
        assertEquals(1.0, ShipFrame.paceTo(coast, null, middle), "a carry that named no middle: a tick");
        assertEquals(1.0, ShipFrame.paceTo(Vec3.ZERO, middle, middle.add(3, 0, 0)), "a coast at rest: a tick");
    }

    @Test
    void aJumpsCoastStartsFromTheClientsOwnCopyAndWaitsForItToArrive() {
        Vec3 by = new Vec3(0, 0, 900);
        Vec3 middle = new Vec3(10, 0, 903);
        assertEquals(new Vec3(10, 0, 901), ShipFrame.jumpedCopy(new Vec3(10, 0, 1), middle, by), "a copy two ticks behind stays two behind");
        assertEquals(new Vec3(10, 0, 901), ShipFrame.jumpedCopy(new Vec3(10, 0, 901), middle, by), "a copy there already is not moved again");
        assertEquals(false, ShipFrame.through(new Vec3(10, 0, 3), middle, 900), "a copy still where the ship jumped from");
        assertEquals(true, ShipFrame.through(new Vec3(10, 0, 960), middle, 900), "a copy a long stall ahead of the coast has arrived");
        assertEquals(false, ShipFrame.through(new Vec3(10, 0, 895), middle, 8), "a short jump's copy not yet moved");
    }

    @Test
    void theCoastsPaceIsWithinNothingAndItsMost() {
        assertEquals(1.0, ShipFrame.pace(Double.NaN), "not a number: the side's own tick");
        assertEquals(1.0, ShipFrame.pace(Double.POSITIVE_INFINITY));
        assertEquals(0.0, ShipFrame.pace(-0.5), "a copy set back: the coast waits");
        assertEquals(8.4, ShipFrame.pace(8.4), "a stall of 0.42 s caught up in one tick: all of it");
        assertEquals(ShipFrame.MOST_PACE, ShipFrame.pace(500.0), "and at most this many");
        assertEquals(0.75, ShipFrame.pace(0.75));
    }

    @Test
    void aTeleportInACarriedFrameLeavesTheBodyAtTheFramesSpeed() {
        Vec3 speed = new Vec3(0.2, -0.1, -0.3);
        Vec3 frame = new Vec3(0.66, 0.0, -0.45);
        assertEquals(frame, ShipFrame.keptInFrame(speed, frame, false, false, false),
                "a teleport set outright (vanilla zeroes the speed): the hull's speed, at rest in the frame");
        assertEquals(new Vec3(0.2, 0.0, -0.45), ShipFrame.keptInFrame(speed, frame, true, false, false), "a relative axis keeps the body's own");
        assertEquals(speed, ShipFrame.keptInFrame(speed, frame, true, true, true), "a relative move keeps it all, as the carry's own");
    }

    @Test
    void onlyAPilotStillByTheirVesselLeavesWithItsSpeed() {
        java.util.UUID ship = new java.util.UUID(1, 2);
        assertTrue(ShipFrame.leftSeat(ship, false, false, false, ship), "got up beside the vessel");
        assertFalse(ShipFrame.leftSeat(null, false, false, false, ship), "sat at no Helm");
        assertFalse(ShipFrame.leftSeat(ship, true, false, false, ship), "still in a seat");
        assertFalse(ShipFrame.leftSeat(ship, false, true, false, ship), "held in a frame, which has its speed");
        assertFalse(ShipFrame.leftSeat(ship, false, false, true, ship), "a catch-up's carry gives the speed itself");
        assertFalse(ShipFrame.leftSeat(ship, false, false, false, null), "moved out of the vessel's reach");
        assertFalse(ShipFrame.leftSeat(ship, false, false, false, new java.util.UUID(3, 4)), "beside another vessel");
    }

    @Test
    void aTeleportIsInTheFrameByTheCoastsMiddleThenByTheVessel() {
        Vec3 middle = new Vec3(100.0, 64.0, 0.0);
        assertEquals(30.0, ShipFrame.frameOff(middle, Double.POSITIVE_INFINITY, new Vec3(130.0, 64.0, 0.0)), 1.0e-9,
                "while it coasts the frame is the coast's middle, whatever the vessel's copy reads");
        assertEquals(7.5, ShipFrame.frameOff(null, 7.5, new Vec3(500.0, 64.0, 0.0)), 1.0e-9, "after the coast it is the vessel's box");
        assertTrue(ShipFrame.frameOff(null, Double.POSITIVE_INFINITY, Vec3.ZERO) > 1.0e9, "no vessel on this side: out of every frame");
    }

    @Test
    void theDampenersHoldIsJudgedOnATicksPull() {
        assertEquals(0.3, ShipFrame.holdShareAtPace(0.3, 1.0), 1.0e-12, "a tick a tick: the share as it is");
        assertEquals(1.2, ShipFrame.holdShareAtPace(0.3, 4.0), 1.0e-12, "four ticks' pull is held as one tick's");
        assertEquals(0.15, ShipFrame.holdShareAtPace(0.3, 0.5), 1.0e-12, "half a tick's pull: half the share");
        assertEquals(0.3, ShipFrame.holdShareAtPace(0.3, 0.0), 1.0e-12, "no pace, next to no pull: the share as it is");
    }
}
