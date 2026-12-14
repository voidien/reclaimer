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
    void aGuestKeepsTheirPlaceToAHullThatTurnedSinceItWoke() {
        Quaterniond still = new Quaterniond();
        Quaterniond quarter = new Quaterniond().rotateY(Math.PI / 2);
        // Only moved: as far as the hull went from where it woke (rejoin-dampener-frame's to - wokeAt).
        assertClose(new Vec3(30, 0, 0), ShipKinematics.keptPlaceBy(new Vec3(10, 1, 0), Vec3.ZERO, still, new Vec3(30, 0, 0), still));
        // Turned a quarter about up while it waited (carried-frame-turn): a guest 10 blocks east of its middle lands 10 blocks north of it,
        // not 10 east, which a hull spun since would put inside its blocks.
        Vec3 by = ShipKinematics.keptPlaceBy(new Vec3(10, 1, 0), Vec3.ZERO, still, new Vec3(30, 0, 0), quarter);
        assertClose(new Vec3(30, 1, -10), new Vec3(10, 1, 0).add(by));
        // Turned from a tilted wake to another tilt: the guest's place in the hull's own coordinates is kept.
        Quaterniond tilted = new Quaterniond().rotateXYZ(0.3, -1.1, 0.7);
        Quaterniond other = new Quaterniond().rotateXYZ(-0.9, 0.4, 2.0);
        Vec3 guest = new Vec3(4, -2, 5);
        Vec3 landed = guest.add(ShipKinematics.keptPlaceBy(guest, new Vec3(1, 2, 3), tilted, new Vec3(-7, 0, 9), other));
        org.joml.Vector3d local = new org.joml.Vector3d(3, -4, 2);
        tilted.transformInverse(local);
        org.joml.Vector3d localNow = new org.joml.Vector3d(landed.x + 7, landed.y, landed.z - 9);
        other.transformInverse(localNow);
        assertTrue(local.distance(localNow) < 1.0E-12, "the guest's place in the hull moved from " + local + " to " + localNow);
    }

    @Test
    void aPlaceInTheHullIsTheOffsetFromItsMiddleTurnedBack() {
        Quaterniond quarter = new Quaterniond().rotateY(Math.PI / 2);
        // Unturned: just the offset from the middle.
        assertClose(new Vec3(3, 1, -2), ShipKinematics.inHull(new Vec3(13, 6, 3), new Vec3(10, 5, 5), new Quaterniond()));
        // Turned a quarter about up: 10 blocks north of the middle (-z) is 10 blocks along the hull's own +x, as keptPlaceBy lands it.
        assertClose(new Vec3(10, 1, 0), ShipKinematics.inHull(new Vec3(30, 1, -10), new Vec3(30, 0, 0), quarter));
        // A guest carried by keptPlaceBy keeps the same place in the hull, however it turned.
        Quaterniond tilted = new Quaterniond().rotateXYZ(0.3, -1.1, 0.7);
        Quaterniond other = new Quaterniond().rotateXYZ(-0.9, 0.4, 2.0);
        Vec3 guest = new Vec3(4, -2, 5);
        Vec3 landed = guest.add(ShipKinematics.keptPlaceBy(guest, new Vec3(1, 2, 3), tilted, new Vec3(-7, 0, 9), other));
        assertTrue(ShipKinematics.inHull(guest, new Vec3(1, 2, 3), tilted)
                .distanceTo(ShipKinematics.inHull(landed, new Vec3(-7, 0, 9), other)) < 1.0E-12, "the place in the hull changed");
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

    @Test
    void theFurthestBlocksPullCountsThePushTheSpinAndItsChangeButNotAField() {
        double tick = 1.0 / 20.0;
        // Speeding up by 1.6 blocks a second in a tick is 32 blocks a second squared: one g, whatever the reach, with no spin.
        assertEquals(32.0, ShipKinematics.furthestPull(Vec3.ZERO, new Vec3(1.6, 0, 0), Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, tick, 50), 1e-9);
        assertEquals(1.0, ShipKinematics.furthestPull(Vec3.ZERO, new Vec3(1.6, 0, 0), Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, tick, 50) / ShipG.G_PER_SECOND_SQUARED, 1e-9);
        // The same change given by a field, which every block falls with alike, is not felt.
        assertEquals(0.0, ShipKinematics.furthestPull(Vec3.ZERO, new Vec3(1.6, 0, 0), Vec3.ZERO, Vec3.ZERO, new Vec3(1.6, 0, 0), tick, 50), 1e-9);
        // Half of it from a field: half is felt.
        assertEquals(16.0, ShipKinematics.furthestPull(Vec3.ZERO, new Vec3(1.6, 0, 0), Vec3.ZERO, Vec3.ZERO, new Vec3(0.8, 0, 0), tick, 50), 1e-9);
        // A steady spin of 2 radians a second holds a block 8 blocks out with 2 * 2 * 8 = 32: one g at the rim.
        assertEquals(32.0, ShipKinematics.furthestPull(Vec3.ZERO, Vec3.ZERO, new Vec3(0, 2, 0), new Vec3(0, 2, 0), Vec3.ZERO, tick, 8), 1e-9);
        // Spinning up by 0.1 radians a second in a tick is 2 radians a second squared: 16 at 8 blocks, on top of the spin's own.
        assertEquals(32.0 + 16.0 * 1 + 0.0, ShipKinematics.furthestPull(Vec3.ZERO, Vec3.ZERO, new Vec3(0, 1.9, 0), new Vec3(0, 2, 0), Vec3.ZERO, tick, 8),
                1e-9);
        // The three are added as if they pointed the same way: the most any block can feel.
        assertEquals(32.0 + 32.0, ShipKinematics.furthestPull(Vec3.ZERO, new Vec3(1.6, 0, 0), new Vec3(0, 2, 0), new Vec3(0, 2, 0), Vec3.ZERO, tick, 8),
                1e-9);
        // No time between the samples, or a reach less than nothing, reads nothing more.
        assertEquals(0.0, ShipKinematics.furthestPull(Vec3.ZERO, new Vec3(1.6, 0, 0), Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 0.0, 8), 1e-9);
        assertEquals(32.0, ShipKinematics.furthestPull(Vec3.ZERO, new Vec3(1.6, 0, 0), Vec3.ZERO, new Vec3(0, 2, 0), Vec3.ZERO, tick, -3), 1e-9);
    }

    /** A look kept in the hull's frame turns with the hull, and the yaw and pitch read off it look that way again (rejoin-hull-place). */
    @Test
    void aLookKeptInTheHullTurnsWithItAndReadsBackAsAPlayersAngles() {
        Quaterniond tilted = new Quaterniond().rotateXYZ(0.3, -1.1, 0.7);
        Vec3 look = Vec3.directionFromRotation(20f, 130f);
        assertClose(look, ShipKinematics.lookAtHull(ShipKinematics.lookInHull(look, tilted), tilted));
        // Kept while the hull stood still, then turned a quarter about up: east becomes north.
        Vec3 kept = ShipKinematics.lookInHull(new Vec3(1, 0, 0), new Quaterniond());
        assertClose(new Vec3(0, 0, -1), ShipKinematics.lookAtHull(kept, new Quaterniond().rotateY(Math.PI / 2)));
        for (float[] angles : new float[][] {{0f, 0f}, {130f, 20f}, {-75f, -60f}, {179f, 89f}}) {
            float[] read = ShipKinematics.yawPitch(Vec3.directionFromRotation(angles[1], angles[0]).scale(3), 0f);
            assertEquals(angles[0], read[0], 0.02, "yaw (vanilla's table of sines is coarse)");
            assertEquals(angles[1], read[1], 0.02, "pitch");
        }
        // Straight down keeps the yaw it is given.
        float[] down = ShipKinematics.yawPitch(new Vec3(0, -1, 0), 42f);
        assertEquals(42f, down[0], 1e-6);
        assertEquals(90f, down[1], 1e-3);
    }
}
