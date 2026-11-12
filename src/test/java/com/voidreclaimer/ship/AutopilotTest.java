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
        assertWay(1, 0, 0, east.facing(new Vector3d(0, 0, -9)));
        assertWay(0, 0.6, -0.8, Autopilot.FaceDirection.of(0, 3, -4).facing(new Vector3d()));
    }

    @Test
    void aDirectionWithNoLengthOrNotANumberIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> Autopilot.FaceDirection.of(0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> Autopilot.FaceDirection.of(1e-9, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> Autopilot.FaceDirection.of(Double.NaN, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> Autopilot.FaceDirection.of(1, Double.POSITIVE_INFINITY, 0));
    }

    @Test
    void faceVelocityLooksTheWayTheVesselGoes() {
        Autopilot.FaceVelocity prograde = new Autopilot.FaceVelocity();
        assertEquals("faceVelocity", prograde.name());
        assertWay(0.6, 0, -0.8, prograde.facing(new Vector3d(3, 0, -4)));
        assertWay(0, -1, 0, prograde.facing(new Vector3d(0, -0.2, 0)));
    }

    @Test
    void faceVelocityAsksNothingOfAVesselGoingNowhere() {
        Autopilot.FaceVelocity prograde = new Autopilot.FaceVelocity();
        assertNull(prograde.facing(new Vector3d()));
        assertNull(prograde.facing(new Vector3d(0.05, 0, 0.05)));
        assertNull(prograde.facing(new Vector3d(Double.NaN, 0, 0)));
    }

    /** What the Helm does with a command's way: hands it to the aim steering as the look, which turns the nose toward it. */
    @Test
    void theAimSteeringTurnsTheNoseTowardACommandsWay() {
        // A ship facing north: right is east, up is up. East is to the right, so the nose must turn right: a turn about up, negative.
        Frame frame = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 0));
        Vector3d east = Autopilot.FaceDirection.of(5, 0, 0).facing(new Vector3d());
        AimController.Request request = new AimController.Request(PilotAxes.NONE, 0, 0, east, new Vector3d(), true, new AimController.Authority(1, 1, 1), Math.toRadians(90));
        Vector3d torque = AimController.Aimed.DEFAULT.torque(frame, request);
        assertEquals(-1.0, torque.y, EPS);
        assertEquals(0.0, torque.x, EPS);
        assertEquals(0.0, torque.z, EPS);
        // A yaw the script holds itself wins on that axis.
        AimController.Request held = new AimController.Request(new PilotAxes(0, 0, 0, 0, 0, 1), 0, 0, east, new Vector3d(), true, new AimController.Authority(1, 1, 1), Math.toRadians(90));
        assertEquals(1.0, AimController.Aimed.DEFAULT.torque(frame, held).y, EPS);
    }
}
