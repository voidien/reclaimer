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
    void faceVelocityAsksNothingOfAVesselGoingNowhere() {
        Autopilot.FaceVelocity prograde = new Autopilot.FaceVelocity();
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d())));
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d(0.05, 0, 0.05))));
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d(0, 0, 0.0999))));
        assertWay(0, 0, 1, prograde.facing(Autopilot.Situation.moving(new Vector3d(0, 0, Autopilot.FaceVelocity.SLOWEST))));
        assertNull(prograde.facing(Autopilot.Situation.moving(new Vector3d(Double.NaN, 0, 0))));
    }

    @Test
    void matchVelocityAsksForTheMatchedVesselsVelocityAndEndsWithoutOne() {
        Autopilot.MatchVelocity match = new Autopilot.MatchVelocity();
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
}
