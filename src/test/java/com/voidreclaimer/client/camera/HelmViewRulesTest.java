package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.camera.HelmViewRules.Cam;
import com.voidreclaimer.client.render.camera.CameraFeedRules;
import java.util.List;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

/** The Helm's full camera view (ship cameras PR 8, {@code cam-helm-view}): the key's order and steps, its ends, and the view's pose. */
class HelmViewRulesTest {
    private static final Cam ONE = new Cam(3, 100L);
    private static final Cam TWO = new Cam(5, 40L);
    private static final Cam TWO_COPY = new Cam(5, 90L);
    private static final Cam THREE = new Cam(9, 10L);

    @Test
    void theKeyStepsByNumberThenBackToThePilotsView() {
        List<Cam> order = HelmViewRules.order(List.of(THREE, TWO_COPY, ONE, TWO));
        assertEquals(List.of(ONE, TWO, TWO_COPY, THREE), order, "by number, and a copy sharing a number by place");
        assertEquals(ONE, HelmViewRules.next(order, null), "from the pilot's view: the first camera");
        assertEquals(TWO, HelmViewRules.next(order, ONE));
        assertEquals(TWO_COPY, HelmViewRules.next(order, TWO), "both copies of camera 5, in turn");
        assertEquals(THREE, HelmViewRules.next(order, TWO_COPY));
        assertNull(HelmViewRules.next(order, THREE), "past the last: back to the pilot's own view");
        assertNull(HelmViewRules.next(List.of(), null), "no camera aboard: the view stays the pilot's");
        // The camera watched went (broken between two presses): the next press goes on from where it stood.
        assertEquals(THREE, HelmViewRules.next(List.of(ONE, THREE), TWO));
        assertEquals(List.of(1, 3, 0), List.of(HelmViewRules.position(order, ONE), HelmViewRules.position(order, TWO_COPY),
                HelmViewRules.position(List.of(ONE, THREE), TWO)), "its place among those aboard, from 1; 0 once it is gone");
    }

    @Test
    void theViewEndsWhenThePilotGetsUpTheVesselChangesOrTheCameraGoes() {
        assertTrue(HelmViewRules.goesOn(true, true, 2));
        assertFalse(HelmViewRules.goesOn(false, true, 2), "got up from the Helm");
        assertFalse(HelmViewRules.goesOn(true, false, 2), "at another vessel's Helm");
        assertFalse(HelmViewRules.goesOn(true, true, 0), "the camera is no longer aboard");
    }

    @Test
    void escEndsTheViewOnlyWhenPressedWhileWatching() {
        assertTrue(HelmViewRules.escEnds(true, false, true));
        assertFalse(HelmViewRules.escEnds(false, false, true), "not watching: Esc pauses as ever");
        assertFalse(HelmViewRules.escEnds(true, true, true), "a screen open: Esc closes it, the view stays");
        assertFalse(HelmViewRules.escEnds(true, false, false), "the window lost focus: the pause menu opens and the view stays");
    }

    @Test
    void theViewLooksAlongTheCamerasTurnAndItsZoomNarrowsIt() {
        // A camera on a wall facing north, turned 30 degrees right, on an unturned vessel: the view reads as one looking that way, level.
        Quaternionf facingNorth = CameraFeedRules.worldTurn(null, 180f, 0f, 30f, 0f);
        float[] angles = HelmViewRules.angles(facingNorth);
        assertArrayEquals(new float[] {-150f, 0f}, angles, 1e-3f, "north is yaw 180; 30 degrees to its right is toward the east");
        // Looking straight down: the pitch is 90 whatever the yaw.
        float[] down = HelmViewRules.angles(CameraFeedRules.worldTurn(null, 0f, 90f, 0f, 0f));
        assertEquals(90f, down[1], 1e-3f);
        assertEquals(70.0, HelmViewRules.fov(1.0), 1e-9, "1x: the camera's own 70 degrees, as its screens");
        assertEquals(Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(35)) / 4)), HelmViewRules.fov(4.0), 1e-9, "4x: a quarter of the tangent");
    }
}
