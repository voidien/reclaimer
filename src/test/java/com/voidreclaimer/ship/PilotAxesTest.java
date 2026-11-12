package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.ThrustAllocator.Frame;
import com.voidreclaimer.ship.ThrustAllocator.Thruster;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The six analog axes a script may fly with, and that a pilot's keys are a special case of them. */
class PilotAxesTest {
    private static final double EPS = 1e-9;
    /** A ship facing north: right is east, up is up. */
    private static final Frame FRAME = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 0));
    /** One jet a way: forward, back, right, left, up, down, all through the centre, so none turns the ship. */
    private static final List<Thruster> SIX = List.of(jet(0, 0, -1), jet(0, 0, 1), jet(1, 0, 0), jet(-1, 0, 0), jet(0, 1, 0), jet(0, -1, 0));

    private static Thruster jet(double px, double py, double pz) {
        return new Thruster(new Vector3d(0, 0, 0), ThrustAllocator.unit(px, py, pz), 100);
    }

    private static PilotInput everyKey(int bits) {
        return new PilotInput((short) bits);
    }

    @Test
    void aPilotsKeysAreAxesOfOneOrNothing() {
        PilotInput keys = PilotInput.of(true, false, false, true, true, false, false, true, true, false, false, true);
        assertEquals(new PilotAxes(1, -1, 1, -1, 1, -1), PilotAxes.of(keys));
        assertEquals(PilotAxes.NONE, PilotAxes.of(PilotInput.NONE));
        // Both keys of an axis held cancel, as they do for the pilot.
        assertEquals(PilotAxes.NONE, PilotAxes.of(everyKey(0xFFF)));
    }

    @Test
    void anAxisIsHeldToItsRangeAndNotANumberIsNothing() {
        PilotAxes axes = new PilotAxes(7, -7, 0.25, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY);
        assertEquals(new PilotAxes(1, -1, 0.25, 0, 1, -1), axes);
        assertEquals(PilotAxes.NONE, new PilotAxes(-0.0, 0, 0, 0, 0, 0), "minus nothing is nothing");
    }

    @Test
    void itKnowsWhichHalfIsTouched() {
        assertFalse(PilotAxes.NONE.isActive());
        PilotAxes moving = new PilotAxes(0, 0, 0.01, 0, 0, 0);
        assertTrue(moving.moves() && !moving.turns() && moving.isActive());
        PilotAxes turning = new PilotAxes(0, 0, 0, 0, -0.01, 0);
        assertTrue(turning.turns() && !turning.moves() && turning.isActive());
    }

    @Test
    void everyCombinationOfKeysFliesTheSameAsItsAxes() {
        Vector3d velocity = new Vector3d(3, -2, 5);
        Vector3d spin = new Vector3d(0.4, -0.3, 0.2);
        for (int bits = 0; bits < 1 << 12; bits++) {
            PilotInput keys = everyKey(bits);
            PilotAxes axes = PilotAxes.of(keys);
            assertArrayEquals(ThrustAllocator.throttles(SIX, FRAME, keys), ThrustAllocator.throttles(SIX, FRAME, axes), "throttles for " + bits);
            assertEquals(ThrustAllocator.keyForce(FRAME, keys), ThrustAllocator.keyForce(FRAME, axes), "force for " + bits);
            assertArrayEquals(ThrustAllocator.holdRequest(FRAME, keys, velocity, spin, true, true, 0.05, 2.0),
                    ThrustAllocator.holdRequest(FRAME, axes, velocity, spin, true, true, 0.05, 2.0), "holds for " + bits);
        }
    }

    @Test
    void halfAnAxisAsksForHalfTheForce() {
        assertEquals(new Vector3d(0, 0, -0.5), ThrustAllocator.keyForce(FRAME, new PilotAxes(0.5, 0, 0, 0, 0, 0)));
        assertEquals(new Vector3d(-0.25, 0.75, 0), ThrustAllocator.keyForce(FRAME, new PilotAxes(0, -0.25, 0.75, 0, 0, 0)));
        // The forward jet half open, the left one a quarter, nothing else.
        assertArrayEquals(new double[] {0.5, 0, 0, 0.25, 0, 0}, ThrustAllocator.throttles(SIX, FRAME, new PilotAxes(0.5, -0.25, 0, 0, 0, 0)), EPS);
    }

    @Test
    void anAxisTouchedAtAllIsNotHeldByTheDampenerOrTheLock() {
        Vector3d velocity = new Vector3d(3, 0, -3);
        Vector3d spin = new Vector3d(0, 0.5, 0.5);
        // A touch of surge: the dampener leaves forward (-Z) alone and still stops the drift east. A touch of yaw: the lock leaves the
        // up axis alone and still stops the spin about the nose's axis.
        Vector3d[] hold = ThrustAllocator.holdRequest(FRAME, new PilotAxes(0.01, 0, 0, 0, 0, 0.01), velocity, spin, true, true, 0.05, 2.0);
        assertEquals(0.0, hold[0].z, EPS, "surge is the script's");
        assertEquals(-1.0, hold[0].x, EPS, "the drift east is stopped");
        assertEquals(0.0, hold[1].y, EPS, "yaw is the script's");
        assertEquals(-0.25, hold[1].z, EPS, "the spin about the nose's axis is pushed against, a quarter of the way to full");
    }

    @Test
    void halfATurnAxisAsksForHalfTheKeyRate() {
        AimController.Authority authority = new AimController.Authority(10, 10, 10);
        double keyRate = Math.toRadians(40);
        // Already turning nose-up at half the key rate: a full axis still pushes, a half axis has what it asked for.
        Vector3d spin = new Vector3d(FRAME.right()).mul(keyRate / 2);
        Vector3d full = AimController.Direct.DEFAULT.torque(FRAME, request(new PilotAxes(0, 0, 0, 0, 1, 0), spin, authority, keyRate));
        Vector3d half = AimController.Direct.DEFAULT.torque(FRAME, request(new PilotAxes(0, 0, 0, 0, 0.5, 0), spin, authority, keyRate));
        assertTrue(full.dot(FRAME.right()) > 0.1, "a full axis wants more spin: " + full);
        assertEquals(0.0, half.dot(FRAME.right()), EPS, "half an axis is content at half the rate");
        // With no rate to hold to, part of an axis is that part of the torque.
        Vector3d raw = AimController.Direct.DEFAULT.torque(FRAME,
                request(new PilotAxes(0, 0, 0, 0, 0.5, 0), new Vector3d(), authority, Double.POSITIVE_INFINITY));
        assertEquals(0.5, raw.dot(FRAME.right()), EPS);
    }

    private static AimController.Request request(PilotAxes axes, Vector3d spin, AimController.Authority authority, double keyRate) {
        return new AimController.Request(axes, 0, 0, FRAME.forward(), spin, true, authority, keyRate);
    }
}
