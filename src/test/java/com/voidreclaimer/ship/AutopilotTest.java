package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.voidreclaimer.ship.ThrustAllocator.Frame;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The autopilot's commands: where each wants the nose. */
class AutopilotTest {
    private static final double EPS = 1e-9;

    private static void assertWay(double x, double y, double z, Vector3d way) {
        assertEquals(x, way.x, EPS);
        assertEquals(y, way.y, EPS);
        assertEquals(z, way.z, EPS);
    }

    @Test
    void aDirectionOfAnyLengthIsHeldAsAUnitVector() {
        Autopilot.FaceDirection east = Autopilot.FaceDirection.of(40, 0, 0);
        assertEquals(new Autopilot.FaceDirection(1, 0, 0), east);
        assertEquals("faceDirection", east.name());
        // Whatever the vessel does, the way stands.
        assertWay(1, 0, 0, east.facing(Autopilot.Situation.moving(new Vector3d(0, 0, -9))));
        assertWay(0, 0.6, -0.8, Autopilot.FaceDirection.of(0, 3, -4).facing(Autopilot.Situation.moving(new Vector3d())));
    }

    @Test
    void aDirectionWithNoLengthOrNotANumberIsRefused() {
        assertEquals("a direction needs three numbers that are not all 0",
                assertThrows(IllegalArgumentException.class, () -> Autopilot.FaceDirection.of(0, 0, -0.0)).getMessage());
        // The message names the argument, as setInput's does.
        assertEquals("bad argument #1 (number expected, got nan)",
                assertThrows(IllegalArgumentException.class, () -> Autopilot.FaceDirection.of(Double.NaN, 1, 0)).getMessage());
        assertEquals("bad argument #2 (number expected, got inf)",
                assertThrows(IllegalArgumentException.class, () -> Autopilot.FaceDirection.of(1, Double.NEGATIVE_INFINITY, 0)).getMessage());
        assertEquals("bad argument #3 (number expected, got nan)",
                assertThrows(IllegalArgumentException.class, () -> Autopilot.FaceDirection.of(1, 0, Double.NaN)).getMessage());
        // Nor can a command be made around of(): a way that is not a number never reaches the steering.
        assertThrows(IllegalArgumentException.class, () -> new Autopilot.FaceDirection(Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Autopilot.FaceDirection(0, 0, Double.POSITIVE_INFINITY));
    }

    @Test
    void aDirectionAsLongOrAsShortAsANumberGoesIsStillAWay() {
        // Their squares overflow or vanish; the ways do not.
        assertWay(0.6, 0, -0.8, Autopilot.FaceDirection.of(3e200, 0, -4e200).facing(Autopilot.Situation.moving(new Vector3d())));
        assertWay(0, 0.6, 0.8, Autopilot.FaceDirection.of(0, 3e-200, 4e-200).facing(Autopilot.Situation.moving(new Vector3d())));
        assertWay(1, 0, 0, Autopilot.FaceDirection.of(1e-7, 0, 0).facing(Autopilot.Situation.moving(new Vector3d())));
        assertWay(0, -1, 0, Autopilot.FaceDirection.of(0, -Double.MIN_VALUE, 0).facing(Autopilot.Situation.moving(new Vector3d())));
    }

    @Test
    void faceVelocityLooksTheWayTheVesselGoes() {
        Autopilot.FaceVelocity prograde = new Autopilot.FaceVelocity();
        assertEquals("faceVelocity", prograde.name());
        assertWay(0.6, 0, -0.8, prograde.facing(Autopilot.Situation.moving(new Vector3d(3, 0, -4))));
        assertWay(0, -1, 0, prograde.facing(Autopilot.Situation.moving(new Vector3d(0, -0.2, 0))));
    }

    @Test
    void theNoseIsOnTheWayWithinTwoDegrees() {
        Vector3d north = new Vector3d(0, 0, -1);
        assertEquals(true, Autopilot.onWay(north, new Vector3d(0, 0, -1)));
        assertEquals(true, Autopilot.onWay(north, new Vector3d(0, 0, -7)));
        assertEquals(true, Autopilot.onWay(north, new Vector3d(Math.sin(Math.toRadians(1.9)), 0, -Math.cos(Math.toRadians(1.9)))));
        assertEquals(false, Autopilot.onWay(north, new Vector3d(Math.sin(Math.toRadians(2.1)), 0, -Math.cos(Math.toRadians(2.1)))));
        assertEquals(false, Autopilot.onWay(north, new Vector3d(1, 0, 0)));
        assertEquals(false, Autopilot.onWay(north, new Vector3d(0, 0, 1)));
    }

    @Test
    void aWayThatIsNotAWayIsNeverReached() {
        Vector3d north = new Vector3d(0, 0, -1);
        assertEquals(false, Autopilot.onWay(north, new Vector3d()));
        assertEquals(false, Autopilot.onWay(new Vector3d(), north));
        assertEquals(false, Autopilot.onWay(north, new Vector3d(Double.NaN, 0, -1)));
        assertEquals(false, Autopilot.onWay(north, new Vector3d(Double.POSITIVE_INFINITY, 0, 0)));
    }

    @Test
    void faceVelocityLooksTheWayTheVesselGoesPastTheOneItMatches() {
        Autopilot.FaceVelocity prograde = new Autopilot.FaceVelocity();
        // 3 east and 4 north to the world, the other vessel 3 east: past it the way is north.
        assertWay(0, 0, -1, prograde.facing(matchedAt(new Vector3d(3, 0, -4), new Vector3d(3, 0, 0))));
        // Going slower than the other vessel, the way is back from it.
        assertWay(-1, 0, 0, prograde.facing(matchedAt(new Vector3d(1, 0, 0), new Vector3d(5, 0, 0))));
        // Going with it, there is nowhere to look, however fast they both go in the world.
        assertNull(prograde.facing(matchedAt(new Vector3d(50, 0, 0), new Vector3d(50, 0, 0))));
        assertNull(prograde.facing(matchedAt(new Vector3d(50, 0, 0), new Vector3d(50.05, 0, 0))));
        // Standing still beside a vessel that goes: the way is where it goes, backwards.
        assertWay(-1, 0, 0, prograde.facing(matchedAt(new Vector3d(), new Vector3d(2, 0, 0))));
        // With none matched, the world's own way, as before.
        assertWay(1, 0, 0, prograde.facing(Autopilot.Situation.moving(new Vector3d(7, 0, 0))));
    }

    private static Autopilot.Situation matchedAt(Vector3d velocity, Vector3d matched) {
        return new Autopilot.Situation(new Vector3d(), velocity, new org.joml.Quaterniond(), new Vector3d(), new Vector3d(), matched);
    }

    @Test
    void faceVelocityAsksNothingOfAVesselGoingNowhere() {
        Autopilot.FaceVelocity prograde = new Autopilot.FaceVelocity();
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d())));
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d(0.05, 0, 0.05))));
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d(0, 0, 0.0999))));
        assertWay(0, 0, 1, prograde.facing(Autopilot.Situation.moving(new Vector3d(0, 0, Autopilot.FaceVelocity.SLOWEST))));
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d(Double.NaN, 0, 0))));
    }

    @Test
    void faceVelocityKeepsItsWishDownToHalfTheSlowestOnceItHasOne() {
        Autopilot.FaceVelocity prograde = new Autopilot.FaceVelocity();
        Vector3d slow = new Vector3d(0, 0, 0.07);
        // Not facing yet, 0.07 a second is going nowhere; having had a way the tick before, it is still going that way.
        assertNull(prograde.facing(Autopilot.Situation.moving(slow)));
        assertNull(prograde.facing(Autopilot.Situation.moving(slow).faced(false)));
        assertWay(0, 0, 1, prograde.facing(Autopilot.Situation.moving(slow).faced(true)));
        // Down to KEEPS it keeps the way, below it the way is gone.
        assertWay(0, 0, 1, prograde.facing(Autopilot.Situation.moving(new Vector3d(0, 0, Autopilot.FaceVelocity.KEEPS)).faced(true)));
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d(0, 0, 0.0499)).faced(true)));
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d()).faced(true)));
        // Past the vessel it matches, the same: the wish is the speed past it.
        assertWay(1, 0, 0, prograde.facing(matchedAt(new Vector3d(5.07, 0, 0), new Vector3d(5, 0, 0)).faced(true)));
        assertNull(prograde.facing(matchedAt(new Vector3d(5.07, 0, 0), new Vector3d(5, 0, 0))));
        // A speed that is not a number is never a way.
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d(Double.NaN, 0, 0)).faced(true)));
    }

    @Test
    void facedIsOnlyWhatTheCommandAsksOfASpeed() {
        Autopilot.Situation was = Autopilot.Situation.moving(new Vector3d(0, 0, 0.07)).faced(true);
        // Another command takes no notice of it.
        assertWay(0, 0, -1, new Autopilot.FaceDirection(0, 0, -1).facing(was));
        assertEquals(true, was.faced());
        assertEquals(false, Autopilot.Situation.moving(new Vector3d()).faced());
        // The copy changes nothing else.
        assertEquals(was.velocity(), was.faced(false).velocity());
    }

    @Test
    void matchVelocityAsksForTheMatchedVesselsVelocityAndEndsWithoutOne() {
        Autopilot.MatchVelocity match = new Autopilot.MatchVelocity(java.util.UUID.randomUUID());
        assertEquals("matchVelocity", match.name());
        // Another vessel's velocity, kept exactly; a command's own is the thrusters' work.
        assertEquals(true, match.keepsPace());
        assertEquals(false, new Autopilot.HoldPosition(0, 0, 0).keepsPace());
        Vector3d none = new Vector3d();
        Autopilot.Situation beside = new Autopilot.Situation(none, new Vector3d(5, 0, 0), new org.joml.Quaterniond(), none, none, new Vector3d(0, 1, -2));
        assertWay(0, 1, -2, match.velocity(beside));
        assertNull(match.ended(beside));
        assertNull(match.facing(beside));
        Autopilot.Situation alone = Autopilot.Situation.moving(new Vector3d(5, 0, 0));
        assertNull(match.velocity(alone));
        assertEquals("out_of_range", match.ended(alone));
        // The other commands never end, with a vessel beside them or none.
        assertNull(new Autopilot.FaceVelocity().ended(alone));
        assertNull(Autopilot.FaceDirection.of(1, 0, 0).ended(alone));
        assertNull(new Autopilot.HoldPosition(1, 2, 3).ended(alone));
        // Holding a spot is against the world, whatever is matched.
        assertEquals(0.0, new Autopilot.HoldPosition(0, 0, 0).velocity(beside).length(), EPS);
    }

    /** What the Helm does with a command's way: hands it to the aim steering as the look, which turns the nose toward it. */
    @Test
    void theAimSteeringTurnsTheNoseTowardACommandsWay() {
        // A ship facing north: right is east, up is up. East is to the right, so the nose must turn right: a turn about up, negative.
        Frame frame = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 0));
        Vector3d east = Autopilot.FaceDirection.of(5, 0, 0).facing(Autopilot.Situation.moving(new Vector3d()));
        AimController.Request request = new AimController.Request(PilotAxes.NONE, 0, 0, east, new Vector3d(), true, new AimController.Authority(1, 1, 1), Math.toRadians(90));
        Vector3d torque = AimController.Aimed.DEFAULT.torque(frame, request);
        assertEquals(-1.0, torque.y, EPS);
        assertEquals(0.0, torque.x, EPS);
        assertEquals(0.0, torque.z, EPS);
        // A yaw the script holds itself wins on that axis.
        AimController.Request held = new AimController.Request(new PilotAxes(0, 0, 0, 0, 0, 1), 0, 0, east, new Vector3d(), true, new AimController.Authority(1, 1, 1), Math.toRadians(90));
        assertEquals(1.0, AimController.Aimed.DEFAULT.torque(frame, held).y, EPS);
    }

    @Test
    void theLastOfADriftIsTakenOffOnlyWhereTheCommandWantsNoSpeed() {
        Vector3d slow = new Vector3d(0.04, -0.03, 0.02);
        // The command wants speed along x and z: there the thrusters do the work.
        assertEquals(new Vector3d(0, -0.03, 0), Autopilot.atRest(slow, new Vector3d(0.5, 0, -0.001)));
        // At its spot it wants none: every slow axis.
        assertEquals(slow, Autopilot.atRest(slow, new Vector3d()));
    }

    @Test
    void aCommandsVelocityStaysUnderTheHelmsCap() {
        // A cap of 5 and a ramp of 1: 4, the same way.
        assertWay(0, 2.4, -3.2, Autopilot.underCap(new Vector3d(0, 4.8, -6.4), 5, 1));
        assertWay(0, 3, 0, Autopilot.underCap(new Vector3d(0, 3, 0), 5, 1));
        // A cap as small as the ramp: half of it.
        assertWay(0.5, 0, 0, Autopilot.underCap(new Vector3d(8, 0, 0), 1, 1));
        // No cap.
        assertWay(8, 0, 0, Autopilot.underCap(new Vector3d(8, 0, 0), 0, 1));
    }

    private static Autopilot.Situation docking(Autopilot.Dock dock) {
        return new Autopilot.Situation(new Vector3d(), new Vector3d(), new org.joml.Quaterniond(), new Vector3d(4, 4, 4), new Vector3d(4, 4, 4), null, dock);
    }

    /** A clamp facing south (its normal +z), the hull's nearest point {@code out} blocks south of the cell in front of it and 2 east. */
    private static Autopilot.Dock dock(org.joml.Quaterniond station, Vector3d nose, double out, boolean ready, boolean refused) {
        return new Autopilot.Dock(new Vector3d(-2, 0, -out), new Vector3d(0, 0, 1), new Vector3d(0, 0.25, 0), station, nose, ready, refused);
    }

    @Test
    void approachDockTurnsTheNoseToTheStationsNearestQuarterTurnAndTheUpToItsUp() {
        Autopilot.ApproachDock command = new Autopilot.ApproachDock();
        assertEquals("approachDock", command.name());
        // A station turned 30 degrees about its up and leaning 20: a nose pointing north is nearest the station's own north.
        org.joml.Quaterniond station = new org.joml.Quaterniond().rotateZ(Math.toRadians(20)).rotateY(Math.toRadians(30));
        Autopilot.Situation vessel = docking(dock(station, new Vector3d(0, 0, -1), 5, true, false));
        Vector3d north = station.transform(new Vector3d(0, 0, -1));
        assertWay(north.x, north.y, north.z, command.facing(vessel));
        Vector3d up = station.transform(new Vector3d(0, 1, 0));
        assertWay(up.x, up.y, up.z, command.level(vessel));
        // Past 45 degrees the next quarter turn is nearer: a nose 50 degrees to the east of the station's north goes to its east.
        Vector3d eastish = station.transform(new Vector3d(Math.sin(Math.toRadians(50)), 0.3, -Math.cos(Math.toRadians(50))).normalize());
        Vector3d east = station.transform(new Vector3d(1, 0, 0));
        assertWay(east.x, east.y, east.z, command.facing(docking(dock(station, eastish, 5, true, false))));
        // A nose straight along the station's up still gets a way.
        assertEquals(1.0, command.facing(docking(dock(station, up, 5, true, false))).length(), EPS);
        // With no clamp in range it asks nothing.
        assertNull(command.facing(docking(null)));
        assertNull(command.level(docking(null)));
        assertNull(command.velocity(docking(null)));
        // The other commands ask nothing of the roll.
        assertNull(new Autopilot.FaceVelocity().level(vessel));
    }

    @Test
    void approachDockClosesOnAClampThatWouldTakeItAndWaitsOffOneThatWouldNot() {
        Autopilot.ApproachDock command = new Autopilot.ApproachDock();
        org.joml.Quaterniond square = new org.joml.Quaterniond();
        Vector3d north = new Vector3d(0, 0, -1);
        // Ready, five blocks out and two to the side: north toward the face and west across, on top of the station's own velocity.
        Vector3d far = command.velocity(docking(dock(square, north, 5, true, false)));
        assertEquals(true, far.z < -0.5 && far.x < -0.5, "closing " + far);
        assertEquals(0.25, far.y, EPS);
        // Nearer, slower.
        Vector3d near = command.velocity(docking(dock(square, north, 1, true, false)));
        assertEquals(true, near.z < 0 && near.z > far.z, near.z + " against " + far.z);
        // Touching the cell's middle it still presses on, half a block to the clamp's face: a block of the hull must fill the cell.
        assertEquals(true, command.velocity(docking(dock(square, north, 0, true, false))).z < 0);
        // Not ready (not powered, blocked, or not lined up): it waits three blocks out, and backs off from nearer.
        assertEquals(true, command.velocity(docking(dock(square, north, 1, false, false))).z > 0);
        Vector3d waiting = command.velocity(docking(new Autopilot.Dock(new Vector3d(0, 0, -3), new Vector3d(0, 0, 1), new Vector3d(), square, north, false, false)));
        assertWay(0, 0, 0, waiting);
    }

    @Test
    void approachDockEndsWhenRefusedOrWithNoClampInRange() {
        Autopilot.ApproachDock command = new Autopilot.ApproachDock();
        org.joml.Quaterniond square = new org.joml.Quaterniond();
        assertNull(command.ended(docking(dock(square, new Vector3d(0, 0, -1), 5, true, false))));
        assertNull(command.ended(docking(dock(square, new Vector3d(0, 0, -1), 5, false, false))));
        assertEquals("refused", command.ended(docking(dock(square, new Vector3d(0, 0, -1), 0, true, true))));
        assertEquals("out_of_range", command.ended(docking(null)));
        assertEquals(false, command.keepsPace());
    }

    @Test
    void aDockingIsInOneOfThreePhasesByTheClampAndWhereTheHullIs() {
        org.joml.Quaterniond square = new org.joml.Quaterniond();
        Vector3d north = new Vector3d(0, 0, -1);
        Vector3d out = new Vector3d(0, 0, 1);
        // Five blocks out and the clamp not ready: still on its way to the waiting spot.
        assertEquals("approaching", Autopilot.ApproachDock.phase(dock(square, north, 5, false, false)));
        // At the spot three blocks out, or half a block off it, and the clamp not ready: waiting.
        assertEquals("waiting", Autopilot.ApproachDock.phase(new Autopilot.Dock(new Vector3d(0, 0, -3), out, new Vector3d(), square, north, false, false)));
        assertEquals("waiting", Autopilot.ApproachDock.phase(new Autopilot.Dock(new Vector3d(0.5, 0, -3), out, new Vector3d(), square, north, false, false)));
        // The clamp would take the vessel: closing, wherever the hull is.
        assertEquals("closing", Autopilot.ApproachDock.phase(new Autopilot.Dock(new Vector3d(0, 0, -3), out, new Vector3d(), square, north, true, false)));
        assertEquals("closing", Autopilot.ApproachDock.phase(dock(square, north, 5, true, false)));
        assertEquals("approaching", Autopilot.ApproachDock.APPROACHING);
        assertEquals("waiting", Autopilot.ApproachDock.WAITING);
        assertEquals("closing", Autopilot.ApproachDock.CLOSING);
    }

    @Test
    void approachDockGivesUpAfterWaitingThirtySecondsOffAClampThatWouldNotTakeIt() {
        Autopilot.ApproachDock command = new Autopilot.ApproachDock();
        org.joml.Quaterniond square = new org.joml.Quaterniond();
        Vector3d north = new Vector3d(0, 0, -1);
        // At the waiting spot, three blocks out from the cell, and the clamp not ready: waiting.
        Autopilot.Dock atSpot = new Autopilot.Dock(new Vector3d(0, 0, -3), new Vector3d(0, 0, 1), new Vector3d(), square, north, false, false);
        assertEquals(true, Autopilot.ApproachDock.waiting(atSpot));
        // Half a block off the spot still is; on its way there from five blocks out and two to the side is not, and neither is a ready clamp.
        assertEquals(true, Autopilot.ApproachDock.waiting(new Autopilot.Dock(new Vector3d(0.5, 0, -3), new Vector3d(0, 0, 1), new Vector3d(), square, north, false, false)));
        assertEquals(false, Autopilot.ApproachDock.waiting(dock(square, north, 5, false, false)));
        assertEquals(false, Autopilot.ApproachDock.waiting(new Autopilot.Dock(new Vector3d(0, 0, -3), new Vector3d(0, 0, 1), new Vector3d(), square, north, true, false)));
        // The Helm counts the ticks: one short of 600 the command stands, at 600 it ends.
        assertEquals(0, atSpot.waited());
        assertEquals(600, Autopilot.ApproachDock.NOT_READY_TICKS);
        assertNull(command.ended(docking(atSpot.waited(599))));
        assertEquals("not_ready", command.ended(docking(atSpot.waited(600))));
        assertEquals("not_ready", com.voidreclaimer.api.event.HelmAutopilotEndedEvent.NOT_READY);
        // A refusal for good is told as that, however long the wait.
        assertEquals("refused", command.ended(docking(new Autopilot.Dock(new Vector3d(0, 0, -3), new Vector3d(0, 0, 1), new Vector3d(), square, north, false, true, 900))));
    }

    /**
     * The Helm's count of a waiting approach: it counts only ticks at the waiting spot, keeps its count while the vessel is nudged
     * off the spot, goes back to 0 when the clamp would take the vessel even for one tick, and starts again from there.
     */
    @Test
    void aClampThatTurnsReadyForAMomentStartsTheWaitAgain() {
        org.joml.Quaterniond square = new org.joml.Quaterniond();
        Vector3d north = new Vector3d(0, 0, -1);
        Autopilot.Dock atSpot = new Autopilot.Dock(new Vector3d(0, 0, -3), new Vector3d(0, 0, 1), new Vector3d(), square, north, false, false);
        Autopilot.Dock offSpot = dock(square, north, 5, false, false);
        Autopilot.Dock ready = new Autopilot.Dock(new Vector3d(0, 0, -3), new Vector3d(0, 0, 1), new Vector3d(), square, north, true, false);
        int waited = 0;
        for (int tick = 0; tick < 400; tick++) {
            waited = Autopilot.ApproachDock.counted(waited, atSpot, 0.0);
        }
        assertEquals(400, waited);
        assertEquals(400, Autopilot.ApproachDock.counted(waited, offSpot, 2.0), "a tick off the spot on its way there neither counts nor starts again");
        assertEquals(0, Autopilot.ApproachDock.counted(waited, ready, 0.0), "one ready tick starts the wait again");
        assertEquals(1, Autopilot.ApproachDock.counted(Autopilot.ApproachDock.counted(waited, ready, 0.0), atSpot, 0.0));
        // So a clamp that is ready for a moment every so often never ends the command, while one that stays not ready does.
        Autopilot.ApproachDock command = new Autopilot.ApproachDock();
        waited = 0;
        for (int tick = 0; tick < 1200; tick++) {
            waited = Autopilot.ApproachDock.counted(waited, tick % 500 == 499 ? ready : atSpot, 0.0);
            assertNull(command.ended(docking(atSpot.waited(waited))), "ended at tick " + tick + " though the clamp was ready every 500");
        }
        waited = Autopilot.ApproachDock.counted(0, ready, 0.0);
        for (int tick = 0; tick < Autopilot.ApproachDock.NOT_READY_TICKS; tick++) {
            waited = Autopilot.ApproachDock.counted(waited, atSpot, 0.0);
        }
        assertEquals("not_ready", command.ended(docking(atSpot.waited(waited))));
    }

    /**
     * A vessel that stops short of its waiting spot, more than a block off it, for good: it is no longer on its way there, so its
     * ticks count as waiting and the command ends {@code not_ready} after 30 seconds, where it used to wait without end (known issue,
     * 2026-11-12). Still moving against the clamp's face, it is on its way, and the count is kept.
     */
    @Test
    void aVesselStoppedShortOfItsWaitingSpotStillGivesUpAfterThirtySeconds() {
        org.joml.Quaterniond square = new org.joml.Quaterniond();
        Vector3d north = new Vector3d(0, 0, -1);
        // Two blocks short of the spot (five out where it waits at three), and two to the side: not at its spot.
        Autopilot.Dock stuck = dock(square, north, 5, false, false);
        assertEquals(false, Autopilot.ApproachDock.waiting(stuck));
        assertEquals(0.1, Autopilot.ApproachDock.STOPPED_BELOW);
        assertEquals(1, Autopilot.ApproachDock.counted(0, stuck, 0.0), "a vessel at rest off its spot waits");
        assertEquals(1, Autopilot.ApproachDock.counted(0, stuck, 0.09), "a drift under a tenth of a block a second is at rest");
        assertEquals(0, Autopilot.ApproachDock.counted(0, stuck, 0.1), "a vessel moving against the face is on its way");
        Autopilot.ApproachDock command = new Autopilot.ApproachDock();
        int waited = 0;
        for (int tick = 0; tick < Autopilot.ApproachDock.NOT_READY_TICKS - 1; tick++) {
            waited = Autopilot.ApproachDock.counted(waited, stuck, 0.0);
        }
        assertNull(command.ended(docking(stuck.waited(waited))));
        waited = Autopilot.ApproachDock.counted(waited, stuck, 0.0);
        assertEquals("not_ready", command.ended(docking(stuck.waited(waited))));
        // A clamp that turns ready still starts the wait again, wherever the vessel stands.
        assertEquals(0, Autopilot.ApproachDock.counted(waited, dock(square, north, 5, true, false), 0.0));
    }

    /**
     * How a script's approach reads the clamp: it goes in only lined up within half the clamp's tolerance and stays going in up to
     * the whole of it; a clamp that just turned the ship away is backed off from; and only a taken landing cell, told to a command
     * older than the clamp's memory, ends it.
     */
    @Test
    void aScriptsApproachGoesInWellLinedUpAndIsOnlyEndedByItsOwnRefusal() {
        var idle = com.voidreclaimer.station.DockingClampBlockEntity.Status.IDLE;
        var misaligned = com.voidreclaimer.station.DockingClampBlockEntity.Status.MISALIGNED;
        var blocked = com.voidreclaimer.station.DockingClampBlockEntity.Status.BLOCKED;
        assertEquals(true, approach(4, 4, true, true, idle).readyToSeat(false));
        assertEquals(false, approach(7, 0, true, true, idle).readyToSeat(false), "it went in 7 degrees off, past half the tolerance");
        assertEquals(false, approach(0, 7, true, true, idle).readyToSeat(false));
        assertEquals(true, approach(7, 7, true, true, idle).readyToSeat(true), "going in, it backed off inside the clamp's tolerance");
        assertEquals(false, approach(11, 0, true, true, idle).readyToSeat(true));
        assertEquals(false, approach(0, 0, false, true, idle).readyToSeat(true));
        assertEquals(false, approach(0, 0, true, false, idle).readyToSeat(true));
        assertEquals(false, approach(0, 0, true, true, misaligned).readyToSeat(true), "it presses on a clamp that just turned it away");
        assertEquals(false, approach(0, 0, true, true, blocked).readyToSeat(true));
        assertEquals(true, approach(0, 0, true, true, blocked).turnedAway(41));
        assertEquals(false, approach(0, 0, true, true, blocked).turnedAway(40), "a refusal from before the command ended it");
        assertEquals(false, approach(0, 0, true, true, misaligned).turnedAway(400), "misaligned ended the command: it lines up again");
        assertEquals(false, approach(0, 0, true, true, idle).turnedAway(400));
    }

    private static DockingApproach approach(double yaw, double level, boolean powered, boolean faceClear, com.voidreclaimer.station.DockingClampBlockEntity.Status refused) {
        return new DockingApproach("", 3, 0, new double[3], yaw, level, 10, powered, faceClear, refused, net.minecraft.world.phys.Vec3.ZERO);
    }

    /** The block an approach brings to the clamp's cell is a real one of the ship's, the nearest; a ship of none has none. */
    @Test
    void theBlockBroughtToTheCellIsTheShipsNearest() {
        java.util.List<net.minecraft.core.BlockPos> spine = java.util.List.of(new net.minecraft.core.BlockPos(0, 0, -4), new net.minecraft.core.BlockPos(-1, 0, -3),
                new net.minecraft.core.BlockPos(0, 0, 2));
        // Off the bow and two to the west: the bounds' nearest corner (-1, 0, -4) is air; the bow block is the nearest real one.
        assertEquals(new net.minecraft.core.BlockPos(0, 0, -4), DockingApproach.nearestBlock(spine, -1.5, 0.5, -7.0));
        assertEquals(new net.minecraft.core.BlockPos(-1, 0, -3), DockingApproach.nearestBlock(spine, -4.0, 0.5, -2.5));
        assertNull(DockingApproach.nearestBlock(java.util.List.of(), 0, 0, 0));
    }

    /** What the Helm does with a command's up: hands it to the aim steering, which rolls the ship toward it. */
    @Test
    void theAimSteeringRollsTheShipTowardACommandsUp() {
        Frame frame = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 0));
        AimController.Authority authority = new AimController.Authority(1, 1, 1);
        // The wanted up leans east, the ship's right: a roll to the right, which is a turn about forward.
        Vector3d leansRight = new Vector3d(1, 1, 0).normalize();
        assertEquals(Math.toRadians(45), AimController.Aimed.rollToward(frame, leansRight), EPS);
        assertEquals(-Math.toRadians(45), AimController.Aimed.rollToward(frame, new Vector3d(-1, 1, 0).normalize()), EPS);
        assertEquals(0.0, AimController.Aimed.rollToward(frame, new Vector3d(0, 0, -1)), EPS);
        // The RCS lock off: the command still rolls it.
        AimController.Request request = new AimController.Request(PilotAxes.NONE, 0, 0, frame.forward(), new Vector3d(), false, authority, Math.toRadians(90), leansRight);
        Vector3d torque = AimController.Aimed.DEFAULT.torque(frame, request);
        assertWay(0, 0, -1, torque);
        // Level already: nothing, and a roll under way is stopped.
        AimController.Request level = new AimController.Request(PilotAxes.NONE, 0, 0, frame.forward(), new Vector3d(0, 0, -0.01), false, authority, Math.toRadians(90), new Vector3d(0, 1, 0));
        assertEquals(true, AimController.Aimed.DEFAULT.torque(frame, level).z > 0);
        // No wanted up, no lock: the roll is left alone, as it was.
        AimController.Request free = new AimController.Request(PilotAxes.NONE, 0, 0, frame.forward(), new Vector3d(0, 0, -0.01), false, authority, Math.toRadians(90));
        assertWay(0, 0, 0, AimController.Aimed.DEFAULT.torque(frame, free));
        // A roll key the script holds wins.
        AimController.Request held = new AimController.Request(new PilotAxes(0, 0, 0, -1, 0, 0), 0, 0, frame.forward(), new Vector3d(), false, authority, Math.toRadians(90), leansRight);
        assertEquals(true, AimController.Aimed.DEFAULT.torque(frame, held).z > 0);
    }
}
