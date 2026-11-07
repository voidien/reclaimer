package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

/** A key row on Controls waiting for a key: modifiers go with the key, a modifier alone binds alone, every mouse button binds. */
class KeyCaptureTest {
    private static final int SHIFT = GLFW.GLFW_KEY_LEFT_SHIFT;
    private static final int CTRL = GLFW.GLFW_KEY_RIGHT_CONTROL;
    private static final int W = GLFW.GLFW_KEY_W;

    @Test
    void aKeyAloneBindsAlone() {
        assertEquals(new KeyCapture.Bound(KeyCapture.NONE, W, 17, false), new KeyCapture().press(W, 17, false));
    }

    @Test
    void aModifierHeldGoesWithTheKey() {
        KeyCapture capture = new KeyCapture();
        assertNull(capture.press(SHIFT, 50, true), "Shift waits for its key");
        assertEquals(new KeyCapture.Bound(SHIFT, W, 17, false), capture.press(W, 17, false));
    }

    @Test
    void aModifierLetGoAloneBindsAlone() {
        KeyCapture capture = new KeyCapture();
        capture.press(CTRL, 105, true);
        assertNull(capture.release(W), "another key coming up changes nothing");
        assertEquals(new KeyCapture.Bound(KeyCapture.NONE, CTRL, KeyCapture.NONE, false), capture.release(CTRL));
    }

    @Test
    void theFirstModifierHeldIsTheOneKept() {
        KeyCapture capture = new KeyCapture();
        capture.press(CTRL, 105, true);
        capture.press(SHIFT, 50, true);
        assertNull(capture.release(SHIFT), "the second modifier is not the key");
        assertEquals(CTRL, capture.press(W, 17, false).modifier());
    }

    @Test
    void everyMouseButtonBindsLeftAndRightToo() {
        for (int button : new int[] {GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, 4}) {
            assertEquals(new KeyCapture.Bound(KeyCapture.NONE, button, KeyCapture.NONE, true), new KeyCapture().button(button));
        }
        KeyCapture capture = new KeyCapture();
        capture.press(SHIFT, 50, true);
        assertEquals(new KeyCapture.Bound(SHIFT, GLFW.GLFW_MOUSE_BUTTON_LEFT, KeyCapture.NONE, true), capture.button(0));
    }

    @Test
    void escGivesUpEvenWithAModifierHeld() {
        KeyCapture capture = new KeyCapture();
        capture.press(SHIFT, 50, true);
        assertTrue(capture.press(GLFW.GLFW_KEY_ESCAPE, 1, false).givenUp());
    }

    @Test
    void aFreshWaitForgetsTheLastModifier() {
        KeyCapture capture = new KeyCapture();
        capture.press(SHIFT, 50, true);
        capture.reset();
        assertEquals(KeyCapture.NONE, capture.press(W, 17, false).modifier());
        assertNull(capture.release(SHIFT), "a modifier pressed before this wait is not the key");
    }
}
