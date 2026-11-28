package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** A body left on a ship keeps its facing in the ship's frame, so a ship that turns turns it ({@link AboardFacing}). */
class AboardFacingTest {
    private static void assertYaw(float expected, float actual, String what) {
        assertEquals(0f, Mth.wrapDegrees(expected - actual), 0.01f, what + ": " + actual + ", not " + expected);
    }

    @Test
    void theLookIsTheGamesOwn() {
        for (float yaw : new float[] {0f, 37f, 90f, -135f, 180f}) {
            for (float pitch : new float[] {-60f, 0f, 45f}) {
                Vec3 game = Vec3.directionFromRotation(pitch, yaw);
                Vector3d ours = AboardFacing.look(yaw, pitch);
                // The game reads its sines from a float table, so it is within about 1e-4 of the exact look.
                assertEquals(0.0, game.distanceTo(new Vec3(ours.x, ours.y, ours.z)), 1.0e-3, "yaw " + yaw + ", pitch " + pitch);
            }
        }
    }

    @Test
    void aShipThatDoesNotTurnLeavesTheFacingAsItWas() {
        Quaterniond tilted = new Quaterniond().rotateY(0.3).rotateX(0.2);
        Vector3d local = AboardFacing.local(tilted, 25f, 15f);
        float[] back = AboardFacing.world(tilted, local.x, local.y, local.z, 0f);
        assertYaw(25f, back[0], "the yaw");
        assertEquals(15f, back[1], 0.01f, "the pitch");
    }

    /** The game's yaw grows clockwise seen from above, and a turn about +Y counter-clockwise, so a quarter turn takes 90 off the yaw. */
    @Test
    void aShipThatTurnsTurnsTheFacingWithIt() {
        Quaterniond parked = new Quaterniond().rotateY(0.3);
        Vector3d local = AboardFacing.local(parked, 10f, 20f);
        Quaterniond turned = new Quaterniond().rotateY(Math.PI / 2).mul(parked);
        float[] now = AboardFacing.world(turned, local.x, local.y, local.z, 10f);
        assertYaw(-80f, now[0], "a quarter turn of the ship");
        assertEquals(20f, now[1], 0.01f, "a turn about up changed the pitch");
        Quaterniond over = new Quaterniond().rotateX(Math.PI / 2).mul(parked);
        float[] pitched = AboardFacing.world(over, local.x, local.y, local.z, 10f);
        assertTrue(Math.abs(pitched[1] - 20f) > 10f, "a ship that pitched over left the body's pitch at " + pitched[1]);
    }

    @Test
    void aBodyLeftLookingStraightDownStillTurnsWithTheShip() {
        for (float pitch : new float[] {90f, -90f}) {
            Vector3d local = AboardFacing.local(new Quaterniond(), 30f, pitch);
            float[] now = AboardFacing.world(new Quaterniond().rotateY(Math.PI / 2), local.x, local.y, local.z, 30f);
            assertYaw(-60f, now[0], "the yaw of a body left at pitch " + pitch);
            assertEquals(Math.signum(pitch) * AboardFacing.STEEPEST, now[1], 0.01f);
        }
    }

    @Test
    void aTurnIsCountedTheShortWayRound() {
        assertTrue(AboardFacing.turned(359f, 1f), "two degrees across 0 counted as none");
        assertFalse(AboardFacing.turned(179.8f, -179.9f), "0.3 degrees across 180 counted as a turn");
        assertFalse(AboardFacing.turned(30f, 30.2f));
        assertTrue(AboardFacing.turned(30f, -60f));
    }
}
