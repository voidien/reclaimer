package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OrbitStateTest {
    /** The owner's call (2026-11-06): the orbit key toggles, it is not held. */
    @Test
    void theKeySwitchesItOnAndOffInThirdPersonOnly() {
        assertTrue(OrbitState.nextOn(false, 1, true), "a press turns it on");
        assertFalse(OrbitState.nextOn(true, 1, true), "a second press turns it off");
        assertTrue(OrbitState.nextOn(true, 0, true), "it stays on with no press");
        assertFalse(OrbitState.nextOn(false, 2, true), "two presses in a tick cancel out");
        assertFalse(OrbitState.nextOn(false, 1, false), "a press in first person does nothing");
        assertFalse(OrbitState.nextOn(true, 0, false), "first person turns it off");
    }

    @Test
    void mouseMovementOrbitsOnlyWhileHeld() {
        OrbitState state = new OrbitState();
        state.tick(false, 100, 100);
        assertFalse(state.offset(), "movement without the key does nothing");
        state.tick(true, 100, 40);
        assertEquals(100 * OrbitState.SENSITIVITY, state.yaw(1f), 1e-4f);
        assertEquals(40 * OrbitState.SENSITIVITY, state.pitch(1f), 1e-4f);
        assertTrue(state.offset());
    }

    @Test
    void theEaseBacksLastTickIsDrawnBetweenItsAnglesNotSnappedHome() {
        OrbitState state = new OrbitState();
        state.tick(true, 100, 0);
        float before = state.yaw(1f);
        // Let go: it eases home each tick, the last small step snapped to none.
        int ticks = 0;
        while (state.yaw(1f) != 0f) {
            before = state.yaw(1f);
            state.tick(false, 0, 0);
            assertTrue(++ticks < 200, "the ease never ended");
        }
        assertTrue(before != 0f, "the ease had a last step to take");
        // On that last tick the camera goes from the last offset to none across the tick, so it is still offset now.
        assertTrue(state.offset(), "the ease's last tick was not drawn: the camera snapped home at its start");
        assertEquals(before / 2f, state.yaw(0.5f), 1e-6f);
        state.tick(false, 0, 0);
        assertFalse(state.offset(), "home at last, nothing left to draw");
    }

    @Test
    void thePlayersSensitivityScalesTheTurnAndInvertSwapsUpAndDown() {
        OrbitState fast = new OrbitState();
        fast.tick(true, 100, 40, 2.0, false);
        assertEquals(200 * OrbitState.SENSITIVITY, fast.yaw(1f), 1e-4f);
        assertEquals(80 * OrbitState.SENSITIVITY, fast.pitch(1f), 1e-4f);
        OrbitState inverted = new OrbitState();
        inverted.tick(true, 100, 40, 1.0, true);
        assertEquals(100 * OrbitState.SENSITIVITY, inverted.yaw(1f), 1e-4f, "left and right stay");
        assertEquals(-40 * OrbitState.SENSITIVITY, inverted.pitch(1f), 1e-4f, "up and down swap");
    }

    @Test
    void pitchIsClampedAndYawWraps() {
        OrbitState state = new OrbitState();
        state.tick(true, 0, 1_000_000);
        assertEquals(OrbitState.MAX_PITCH, state.pitch(1f), 1e-4f);
        state.tick(true, 0, -2_000_000);
        assertEquals(-OrbitState.MAX_PITCH, state.pitch(1f), 1e-4f);
        OrbitState turned = new OrbitState();
        turned.tick(true, 400 / OrbitState.SENSITIVITY, 0);
        assertEquals(40f, turned.yaw(1f), 1e-2f, "400 degrees is 40");
    }

    @Test
    void theCameraEasesBackBehindTheBodyAfterRelease() {
        OrbitState state = new OrbitState();
        state.tick(true, 600, 200);
        for (int i = 0; i < 60; i++) {
            state.tick(false, 0, 0);
        }
        assertFalse(state.offset());
        assertEquals(0f, state.yaw(1f));
    }

    @Test
    void zoomIsClampedAndScrollingInShortensTheDistance() {
        OrbitState state = new OrbitState();
        state.scroll(1);
        assertTrue(state.zoom() < 1f, "scrolling up zooms in");
        state.scroll(-1);
        assertEquals(1f, state.zoom(), 1e-4f);
        state.scroll(1000);
        assertEquals(OrbitState.MIN_ZOOM, state.zoom(), 1e-4f);
        state.scroll(-1000);
        assertEquals(OrbitState.MAX_ZOOM, state.zoom(), 1e-4f);
        state.reset();
        assertEquals(1f, state.zoom());
    }

    @Test
    void holdingTheCameraPastHalfWayRoundDoesNotSpinTheBlend() {
        OrbitState state = new OrbitState();
        state.tick(true, 179 / OrbitState.SENSITIVITY, 0);
        state.tick(true, 2 / OrbitState.SENSITIVITY, 0);
        assertEquals(-179f, state.yaw(1f), 1e-2f, "the yaw wraps");
        assertEquals(180f, Math.abs(state.yaw(0.5f)), 1e-2f, "half a tick in, the blend is between the two sides, not across the circle");
    }

    @Test
    void theReturnTakesTheShortWayRound() {
        OrbitState state = new OrbitState();
        state.tick(true, 170 / OrbitState.SENSITIVITY, 0);
        state.tick(true, 20 / OrbitState.SENSITIVITY, 0); // 190 degrees wraps to -170
        state.tick(false, 0, 0);
        float blended = state.yaw(0.5f);
        assertTrue(Math.abs(blended) > 100f, "blending between ticks must not swing through zero: " + blended);
    }

    /** The Free Look key swings the camera in any view while held; the orbit toggle only in third person; a screen stops both. */
    @Test
    void freeLookSwingsTheCameraInFirstPersonToo() {
        assertTrue(OrbitState.swings(false, false, true, false));
        assertTrue(OrbitState.swings(true, false, true, false));
        assertTrue(OrbitState.swings(true, true, false, false));
        assertFalse(OrbitState.swings(false, true, false, false));
        assertFalse(OrbitState.swings(true, false, false, false));
        assertFalse(OrbitState.swings(true, true, true, true));
    }
}
