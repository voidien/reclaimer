package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BodyLookTurnTest {
    /** Where the nose of a rig ends up: built facing +Z it needs a rig yaw of 180, built facing -Z it needs none. */
    private static Vector3f nose(float yaw, float pitch, float rigYaw) {
        Vector3f built = new Vector3f(0f, 0f, rigYaw == 180f ? 1f : -1f);
        return BodyLook.turn(yaw, pitch, rigYaw).transform(built);
    }

    private static void assertNose(float x, float y, float z, Vector3f nose) {
        assertEquals(x, nose.x, 1e-3f, "x");
        assertEquals(y, nose.y, 1e-3f, "y");
        assertEquals(z, nose.z, 1e-3f, "z");
    }

    /** The common copy, for the boxes: a model and its boxes must never turn differently. */
    @Test
    void theBoxesTurnAsTheModelDoes() {
        for (float yaw : new float[] {0f, 37f, -120f, 180f}) {
            for (float pitch : new float[] {0f, 25f, -60f}) {
                Vector3f model = BodyLook.turn(yaw, pitch, 0f).transform(new Vector3f(1f, 2f, 3f));
                org.joml.Vector3d boxes = com.voidreclaimer.body.BodyBoxes.turn(yaw, pitch).transform(new org.joml.Vector3d(1, 2, 3));
                assertNose((float) boxes.x, (float) boxes.y, (float) boxes.z, model);
            }
        }
    }

    /** A rolled flyer's model stands along the axes its thrust goes along and its camera shows (the owner's report of 2026-11-09). */
    @Test
    void aRolledModelStandsAlongItsFlightAxes() {
        java.util.Random random = new java.util.Random(11);
        for (int i = 0; i < 200; i++) {
            float yaw = random.nextFloat() * 720f - 360f;
            float pitch = random.nextFloat() * 180f - 90f;
            float roll = random.nextFloat() * 360f - 180f;
            com.voidreclaimer.flight.FlightAttitude.Basis axes = new com.voidreclaimer.flight.FlightAttitude(yaw, pitch, roll).basis();
            // Rig yaw 0: the nose is local -Z.
            Vector3f nose = BodyLook.turn(yaw, pitch, roll, 0f).transform(new Vector3f(0f, 0f, -1f));
            Vector3f up = BodyLook.turn(yaw, pitch, roll, 0f).transform(new Vector3f(0f, 1f, 0f));
            String at = " at yaw " + yaw + ", pitch " + pitch + ", roll " + roll;
            assertNose((float) axes.forward().x, (float) axes.forward().y, (float) axes.forward().z, nose);
            assertEquals(axes.up().x, up.x, 1e-3f, "up x" + at);
            assertEquals(axes.up().y, up.y, 1e-3f, "up y" + at);
            assertEquals(axes.up().z, up.z, 1e-3f, "up z" + at);
        }
    }

    @Test
    void aBoneHiddenAloneKeepsItsChildren() {
        software.bernie.geckolib.cache.object.GeoBone bone = new software.bernie.geckolib.cache.object.GeoBone(null, "root", false, null, false, null);
        BodyLook.hideAlone(bone, true);
        assertEquals(true, bone.isHidden(), "the bone's own cubes stay");
        assertEquals(false, bone.isHidingChildren(), "a Mech with no pelvis would lose its chest");
        BodyLook.hideAlone(bone, false);
        assertEquals(false, bone.isHidden());
    }

    @Test
    void levelBodiesFaceWhereTheyLookWhicheverWayTheRigWasBuilt() {
        for (float rigYaw : new float[] {0f, 180f}) {
            assertNose(0f, 0f, 1f, nose(0f, 0f, rigYaw));
            assertNose(-1f, 0f, 0f, nose(90f, 0f, rigYaw));
        }
    }

    @Test
    void lookingDownPointsTheNoseDownOnEveryRig() {
        float down = (float) Math.sin(Math.toRadians(50f));
        float along = (float) Math.cos(Math.toRadians(50f));
        for (float rigYaw : new float[] {0f, 180f}) {
            assertNose(0f, -down, along, nose(0f, 50f, rigYaw));
            assertNose(-along, -down, 0f, nose(90f, 50f, rigYaw));
            assertNose(0f, down, along, nose(0f, -50f, rigYaw));
        }
    }
}
