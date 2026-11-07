package com.voidreclaimer.client.screen;

import javax.annotation.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * What a key row on the Codex's Controls makes of the keys and buttons pressed while it waits for a key (docs/design/ui.md, "The
 * Codex"; the owner's answer of 2026-11-07: modifiers and every mouse button bind). A key, or any mouse button, becomes the binding
 * together with the modifier held when it went down; a modifier pressed and let go with nothing else becomes the binding alone; Esc
 * gives up. Pure: GLFW codes in, a {@link Bound} out, so the order of presses is tested without a window.
 */
final class KeyCapture {
    /** No key: a modifier not held, or the code of a key known only by its scan code. */
    static final int NONE = GLFW.GLFW_KEY_UNKNOWN;

    /** How waiting ends: the key or mouse button chosen and the modifier key held with it ({@link #NONE} for none). */
    record Bound(int modifier, int code, int scanCode, boolean mouse) {
        /** Esc: the old key stays. */
        static final Bound GIVE_UP = new Bound(NONE, NONE, NONE, false);

        boolean givenUp() {
            return equals(GIVE_UP);
        }
    }

    /** The first modifier key held down while waiting, or {@link #NONE}. */
    private int modifier = NONE;

    /** Starts waiting afresh, as when a key row is clicked. */
    void reset() {
        modifier = NONE;
    }

    /**
     * A key went down; {@code isModifier} when it is Ctrl, Shift or Alt (or what the platform uses for them). Null while still
     * waiting: a modifier waits for the key it goes with.
     */
    @Nullable
    Bound press(int keyCode, int scanCode, boolean isModifier) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            return Bound.GIVE_UP;
        }
        if (isModifier) {
            if (modifier == NONE) {
                modifier = keyCode;
            }
            return null;
        }
        return new Bound(modifier, keyCode, scanCode, false);
    }

    /** A key came up: the modifier held, let go with no other key, is the binding alone; null for any other key. */
    @Nullable
    Bound release(int keyCode) {
        if (keyCode == NONE || keyCode != modifier) {
            return null;
        }
        return new Bound(NONE, keyCode, NONE, false);
    }

    /** A mouse button went down: it is the binding, with the modifier held if any. */
    Bound button(int button) {
        return new Bound(modifier, button, NONE, true);
    }
}
