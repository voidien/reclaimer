package com.voidreclaimer.client.hud;

/**
 * When the weak-signal warning sounds (the owner's answer of 2026-11-12: a soft tone once when it first shows). Once as the
 * warning comes up, and not again until the link has ended, been lost, or come back clear of the line by {@link #CLEAR}: a
 * body drifting along the line would otherwise chime every second.
 */
final class WeakSignalTone {
    /** How far over the line a signal must come back before the tone may sound again. */
    static final double CLEAR = 0.1;
    private boolean sounded;

    /** One frame: {@code weak} is whether the warning shows now. True when the tone should play. */
    boolean note(boolean linked, boolean weak, double strength, double below) {
        if (!linked || strength <= 0 || strength >= below + CLEAR) {
            sounded = false;
            return false;
        }
        if (weak && !sounded) {
            sounded = true;
            return true;
        }
        return false;
    }

    boolean sounded() {
        return sounded;
    }

    void reset() {
        sounded = false;
    }
}
