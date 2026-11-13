package com.voidreclaimer.client.hud;

/**
 * How far the top right corner (the signal bars and the map) steps down for our toasts (i162, 2026-11-12): a toast draws at the top
 * right, over the map, for its ten seconds. Each of our toasts says where its bottom edge is as it draws, and the corner starts below
 * the lowest one said in the last few frames. Toasts draw after the HUD, so the corner follows a frame behind. No game classes, so it
 * is unit-tested. Vanilla's own toasts (advancements, recipes) say nothing here and still draw over the corner.
 */
public final class ToastClearance {
    /** How long a toast's word holds, in ms: a few frames, so a skipped frame does not make the corner jump up and back. */
    static final long FRESH_MS = 150;
    /** The gap between the lowest toast and the corner's pieces. */
    static final int GAP = 2;

    private long at = Long.MIN_VALUE / 2;
    private int bottom;

    /** A toast drawn at {@code nowMs} reaches down to {@code toastBottom}, in GUI pixels from the screen's top. */
    public void note(long nowMs, int toastBottom) {
        if (toastBottom >= bottom || nowMs - at > FRESH_MS) {
            bottom = toastBottom;
            at = nowMs;
        }
    }

    /** How far down the corner starts at {@code nowMs}: under the lowest toast still fresh, or 0 with none. */
    public int drop(long nowMs) {
        return nowMs - at > FRESH_MS || bottom <= 0 ? 0 : bottom + GAP;
    }

    /** Forgets every toast, as on leaving a world. */
    public void reset() {
        at = Long.MIN_VALUE / 2;
        bottom = 0;
    }
}
