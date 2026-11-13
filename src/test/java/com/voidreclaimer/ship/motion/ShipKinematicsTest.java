package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.junit.jupiter.api.Test;

/** The ship layer's plain maths. */
class ShipKinematicsTest {
    private static void assertClose(Vec3 expected, Vec3 actual) {
        assertTrue(expected.distanceTo(actual) < 1.0E-12, "expected " + expected + ", was " + actual);
    }

    @Test
    void aPointGoesWithTheShipAndRoundItsCentre() {
        Vec3 centre = new Vec3(10, 0, 0);
        // Turning about up at 1 rad/s: a point 2 blocks east of the centre goes north (−z) at 2 blocks a second.
        assertClose(new Vec3(0, 0, -2), ShipKinematics.pointVelocity(Vec3.ZERO, new Vec3(0, 1, 0), centre, new Vec3(12, 0, 0)));
        // The centre itself goes only with the ship.
        assertClose(new Vec3(1, 2, 3), ShipKinematics.pointVelocity(new Vec3(1, 2, 3), new Vec3(0, 1, 0), centre, centre));
        assertClose(new Vec3(1, 0, -2), ShipKinematics.pointVelocity(new Vec3(1, 0, 0), new Vec3(0, 1, 0), centre, new Vec3(12, 0, 0)));
    }

    @Test
    void aPointCarriedWithTheShipKeepsItsPlaceOnIt() {
        Quaterniond still = new Quaterniond();
        // Only moved: the point moves as far as the ship did.
        assertClose(new Vec3(13, 1, 0), ShipKinematics.carried(new Vec3(3, 1, 0), Vec3.ZERO, still, new Vec3(10, 0, 0), still));
        // Turned a quarter about up since: a point 2 blocks east of the ship's place is now 2 blocks north of it (east turned by +90° about y).
        Quaterniond quarter = new Quaterniond().rotateY(Math.PI / 2);
        assertClose(new Vec3(10, 0, -2), ShipKinematics.carried(new Vec3(2, 0, 0), Vec3.ZERO, still, new Vec3(10, 0, 0), quarter));
        // Turned back: carrying it there and back again gives the point itself.
        Quaterniond tilted = new Quaterniond().rotateXYZ(0.3, -1.1, 0.7);
        Vec3 there = ShipKinematics.carried(new Vec3(4, -2, 5), new Vec3(1, 2, 3), tilted, new Vec3(-7, 0, 9), quarter);
        assertClose(new Vec3(4, -2, 5), ShipKinematics.carried(there, new Vec3(-7, 0, 9), quarter, new Vec3(1, 2, 3), tilted));
        // The same pose then and now: the point stays.
        assertClose(new Vec3(4, -2, 5), ShipKinematics.carried(new Vec3(4, -2, 5), new Vec3(1, 2, 3), tilted, new Vec3(1, 2, 3), tilted));
    }

    @Test
    void theRoundingStepGrowsWithTheDistanceFromTheOrigin() {
        // As measured by shipPrecisionBench: fine near the origin, 0.03 blocks 315,000 out.
        assertEquals(Math.ulp(1000f), ShipKinematics.roundingStep(new Vec3(1000, 200, -40)), 0.0);
        assertEquals(0.03125, ShipKinematics.roundingStep(new Vec3(315_000, 230, 0)), 0.0);
        // The largest coordinate, on any axis, sets it.
        assertEquals(0.03125, ShipKinematics.roundingStep(new Vec3(5, 230, -315_000)), 0.0);
        assertTrue(ShipKinematics.roundingStep(new Vec3(1_000_000, 0, 0)) > ShipKinematics.roundingStep(new Vec3(315_000, 0, 0)));
    }

    @Test
    void aSpeedASecondIsATwentiethOfItATick() {
        assertClose(new Vec3(0.05, 0, -0.1), ShipKinematics.perTick(new Vec3(1, 0, -2)));
    }
}
