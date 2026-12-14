package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class EyeSettleTest {
    private static final double FRAME = 1.0 / 60.0;
    private static final Vector3d WORLD_UP = new Vector3d(0.0, 2.0, 0.0);
    private static final Vector3d DECK_OVER = new Vector3d(0.0, -2.0, 0.0);

    /** The camera vanilla draws looking along yaw 0, level, rolled {@code roll} degrees. */
    private static Quaternionf camera(float roll) {
        return new Quaternionf().rotationYXZ((float) Math.PI, 0f, -(float) Math.toRadians(roll));
    }

    private static Vector3d inView(Vector3d eyes, float roll) {
        return eyes.rotate(new org.joml.Quaterniond(camera(roll)).conjugate(), new Vector3d());
    }

    private static void assertNear(Vector3d expected, Vector3d actual) {
        assertEquals(0.0, expected.distance(actual), 1e-4, () -> "expected " + expected + " but drew " + actual);
    }

    @Test
    void heldTheEyesAreWhereTheFrameSays() {
        EyeSettle eyes = new EyeSettle();
        assertNear(WORLD_UP, eyes.shown(WORLD_UP, true, camera(0f), 0f, FRAME));
        Vector3d tilted = new Vector3d(0.0, 2.0, 0.0).rotateZ(Math.toRadians(3.0));
        // A deck turning a few degrees a frame is drawn as it is, not eased.
        assertNear(tilted, eyes.shown(tilted, true, camera(0f), 0f, FRAME));
        assertFalse(eyes.easing());
    }

    @Test
    void letGoOffADeckTurnedOverTheEyesEaseOverASecondNotOneFrame() {
        EyeSettle eyes = new EyeSettle();
        eyes.shown(DECK_OVER, true, camera(0f), 0f, FRAME);
        // The frame it is let go, the eyes stay where they were drawn.
        Vector3d last = eyes.shown(WORLD_UP, false, camera(0f), 0f, FRAME);
        assertNear(DECK_OVER, last);
        int frames = 1;
        double most = 0.0;
        while (eyes.easing()) {
            Vector3d now = eyes.shown(WORLD_UP, false, camera(0f), 0f, FRAME);
            most = Math.max(most, now.distance(last));
            last = now;
            frames++;
        }
        assertNear(WORLD_UP, last);
        // Half a turn at the roll's ease, 180 degrees a second: a second, give or take a frame.
        assertEquals(60, frames, 1);
        assertTrue(most < 4.0 / 50.0, "a frame moved the eyes " + most);
    }

    @Test
    void aViewRollingBackCarriesTheEyesRoundWithIt() {
        EyeSettle eyes = new EyeSettle();
        // Held on a deck rolled 90° about the look: the eyes along the frame's up, the view rolled with it.
        Vector3d deckUp = new Vector3d(0.0, 2.0, 0.0).rotate(new org.joml.Quaterniond().rotationYXZ(Math.PI, 0.0, -Math.toRadians(90.0)));
        eyes.shown(deckUp, true, camera(90f), 0f, FRAME);
        float offset = 90f;
        Vector3d last = eyes.shown(WORLD_UP, false, camera(offset), offset, FRAME);
        assertNear(deckUp, last);
        while (offset != 0f) {
            offset = RollSettle.ease(offset, FRAME);
            Vector3d now = eyes.shown(WORLD_UP, false, camera(offset), offset, FRAME);
            // Round, not through the body, and turned with the view: the eyes stay put in the camera's own axes.
            assertEquals(2.0, now.length(), 1e-4);
            Vector3d inView = now.rotate(new org.joml.Quaterniond(camera(offset)).conjugate(), new Vector3d());
            assertNear(new Vector3d(0.0, 2.0, 0.0), inView);
            last = now;
        }
        assertNear(WORLD_UP, last);
        // At most a frame later than the view's own ease.
        assertNear(WORLD_UP, eyes.shown(WORLD_UP, false, camera(0f), 0f, FRAME));
        assertFalse(eyes.easing());
    }

    @Test
    void aRollEaseStartingAgainHalfwayDoesntJumpTheEyes() {
        EyeSettle eyes = new EyeSettle();
        Vector3d deckUp = new Vector3d(0.0, 2.0, 0.0).rotate(new org.joml.Quaterniond().rotationYXZ(Math.PI, 0.0, -Math.toRadians(90.0)));
        eyes.shown(deckUp, true, camera(90f), 0f, FRAME);
        float drawn = 90f;
        float target = 0f;
        Vector3d last = inView(eyes.shown(WORLD_UP, false, camera(drawn), drawn - target, FRAME), drawn);
        for (int i = 0; i < 40; i++) {
            if (i == 5) {
                // The take-off's roll arrives a tick after the let-go: the view stays where it was drawn, its target moves.
                target = 30f;
            }
            drawn = target + RollSettle.ease(drawn - target, FRAME);
            // Against the view, as the camera check measures it: no further than the eyes swing round the feet at the ease's rate.
            Vector3d now = inView(eyes.shown(WORLD_UP, false, camera(drawn), drawn - target, FRAME), drawn);
            assertTrue(now.distance(last) <= 2.0 * Math.toRadians(3.0) + 1e-6, "frame " + i + " moved the eyes " + now.distance(last));
            last = now;
        }
    }

    @Test
    void takenAgainTheyEaseBack() {
        EyeSettle eyes = new EyeSettle();
        eyes.shown(WORLD_UP, false, camera(0f), 0f, FRAME);
        assertNear(WORLD_UP, eyes.shown(DECK_OVER, true, camera(0f), 0f, FRAME));
        assertTrue(eyes.easing());
    }
}
