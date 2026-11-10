package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SpinGravityTest {
    private static final double EPS = 1.0E-12;
    private static final Vec3 CENTRE = new Vec3(100.0, 50.0, -20.0);
    private static final Vec3 ABOUT_Y = new Vec3(0.0, 0.5, 0.0);

    @Test
    void thePullIsStraightOutFromTheAxisAndGrowsWithTheDistance() {
        Vec3 near = SpinGravity.pull(ABOUT_Y, CENTRE, CENTRE.add(4.0, 7.0, 0.0), 0.1);
        // 0.5 rad/s squared times 4 blocks is 1 block a second squared: 1/400 a tick squared.
        assertEquals(1.0 / 400.0, near.x, EPS, "out along x: " + near);
        assertEquals(0.0, near.y, EPS, "nothing along the axis, however far up it: " + near);
        assertEquals(0.0, near.z, EPS);
        Vec3 far = SpinGravity.pull(ABOUT_Y, CENTRE, CENTRE.add(0.0, 0.0, -8.0), 0.1);
        assertEquals(-2.0 / 400.0, far.z, EPS, "twice as far out, twice the pull, out along -z: " + far);
        assertEquals(far, SpinGravity.pull(ABOUT_Y.scale(-1.0), CENTRE, CENTRE.add(0.0, 0.0, -8.0), 0.1), "which way it turns makes no difference");
    }

    @Test
    void twiceTheSpinIsFourTimesThePull() {
        Vec3 at = CENTRE.add(3.0, 0.0, 0.0);
        double slow = SpinGravity.pull(ABOUT_Y, CENTRE, at, 0.1).length();
        double fast = SpinGravity.pull(ABOUT_Y.scale(2.0), CENTRE, at, 0.1).length();
        assertEquals(4.0 * slow, fast, EPS);
    }

    @Test
    void aTiltedAxisPullsAtRightAnglesToIt() {
        Vec3 spin = new Vec3(1.0, 1.0, 0.0).normalize().scale(0.8);
        Vec3 pull = SpinGravity.pull(spin, CENTRE, CENTRE.add(5.0, -2.0, 3.0), 0.1);
        assertTrue(pull.length() > 0.0);
        assertEquals(0.0, pull.dot(spin), EPS, "no part of the pull lies along the axis: " + pull);
    }

    @Test
    void aSlowShipAndTheAxisItselfPullNothing() {
        Vec3 at = CENTRE.add(6.0, 0.0, 0.0);
        assertEquals(Vec3.ZERO, SpinGravity.pull(new Vec3(0.0, 0.1, 0.0), CENTRE, at, 0.1), "at the threshold nothing is pulled");
        assertEquals(Vec3.ZERO, SpinGravity.pull(new Vec3(0.0, 0.05, 0.0), CENTRE, at, 0.1));
        assertTrue(SpinGravity.pull(new Vec3(0.0, 0.11, 0.0), CENTRE, at, 0.1).length() > 0.0, "just over it, it is");
        assertEquals(Vec3.ZERO, SpinGravity.pull(Vec3.ZERO, CENTRE, at, 0.0), "a ship at rest pulls nothing with no threshold either");
        assertEquals(Vec3.ZERO, SpinGravity.pull(ABOUT_Y, CENTRE, CENTRE.add(0.0, 9.0, 0.0), 0.1), "on the axis there is no way out");
        assertEquals(Vec3.ZERO, SpinGravity.pull(new Vec3(Double.NaN, 0.0, 0.0), CENTRE, at, 0.1), "a spin that is no number pulls nothing");
    }

    @Test
    void theSpinIsReadFromTwoOrientations() {
        org.joml.Quaterniond then = new org.joml.Quaterniond().rotateX(0.4).rotateZ(-1.1);
        // Turned 0.6 radians about the world's y in 20 ticks, one second: 0.6 radians a second about y.
        org.joml.Quaterniond now = new org.joml.Quaterniond().rotateY(0.6).mul(then);
        Vec3 spin = SpinGravity.spin(then, now, 20.0);
        assertEquals(0.0, spin.x, 1.0E-9, "about the world's y only: " + spin);
        assertEquals(0.6, spin.y, 1.0E-9);
        assertEquals(0.0, spin.z, 1.0E-9);
        assertEquals(1.2, SpinGravity.spin(then, now, 10.0).y, 1.0E-9, "the same turn in half the time is twice the spin");
        Vec3 back = SpinGravity.spin(now, then, 20.0);
        assertEquals(-0.6, back.y, 1.0E-9, "the other way round, the other sign: " + back);
        org.joml.Quaterniond tilted = new org.joml.Quaterniond().rotateAxis(0.3, 0.6, 0.0, 0.8).mul(then);
        Vec3 about = SpinGravity.spin(then, tilted, 20.0);
        assertEquals(0.3 * 0.6, about.x, 1.0E-9, "along a tilted axis: " + about);
        assertEquals(0.3 * 0.8, about.z, 1.0E-9);
        assertEquals(Vec3.ZERO, SpinGravity.spin(then, then, 20.0), "a ship that has not turned");
        assertEquals(Vec3.ZERO, SpinGravity.spin(then, now, 0.0), "no time between the two");
        // The same orientation written with the other sign is no turn of a whole circle.
        org.joml.Quaterniond flipped = new org.joml.Quaterniond(-now.x, -now.y, -now.z, -now.w);
        assertEquals(0.6, SpinGravity.spin(then, flipped, 20.0).y, 1.0E-9, "a quaternion and its negative are one orientation");
    }

    @Test
    void thePullNeverPassesNormalGravity() {
        Vec3 pull = SpinGravity.pull(new Vec3(0.0, 20.0, 0.0), CENTRE, CENTRE.add(50.0, 0.0, 0.0), 0.1);
        assertEquals(GravityField.NORMAL, pull.length(), EPS);
        assertEquals(GravityField.NORMAL, pull.x, EPS, "still straight out: " + pull);
    }
}
