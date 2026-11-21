package com.voidreclaimer.client.hud;

import javax.annotation.Nullable;

/**
 * How far the top right corner (the signal bars and the map) steps down for our toasts (i162, 2026-11-12): a toast draws at the top
 * right, over the map, for its ten seconds. Each of our toasts says where its left and bottom edges are as it draws, and the corner
 * starts below the lowest one said in the last few frames, while the stack at the top centre, and Jade's box there, keep left of the leftmost (2026-11-21:
 * First Dust's toast covered the end of the cloud's name there). Toasts draw after the HUD, so both follow a frame behind. No game
 * classes, so it is unit-tested. Vanilla's own toasts (advancements, recipes) say nothing here and still draw over the corner.
 */
public final class ToastClearance {
    /** How long a toast's word holds, in ms: a few frames, so a skipped frame does not make the corner jump up and back. */
    static final long FRESH_MS = 150;
    /** The gap between the lowest toast and the corner's pieces. */
    static final int GAP = 2;

    /** What {@link #left} gives with no toast fresh: further right than any screen, so it clears nothing. */
    public static final int NONE = Integer.MAX_VALUE;

    private long at = Long.MIN_VALUE / 2;
    private int bottom;
    private long leftAt = Long.MIN_VALUE / 2;
    private int left = NONE;

    /**
     * A toast drawn at {@code nowMs} starts at {@code toastLeft} and reaches down to {@code toastBottom}, in GUI pixels from the screen's
     * left and top.
     */
    public void note(long nowMs, int toastLeft, int toastBottom) {
        if (toastBottom >= bottom || nowMs - at > FRESH_MS) {
            bottom = toastBottom;
            at = nowMs;
        }
        if (toastLeft <= left || nowMs - leftAt > FRESH_MS) {
            left = toastLeft;
            leftAt = nowMs;
        }
    }

    /** Where the leftmost toast still fresh at {@code nowMs} starts, in GUI pixels from the screen's left: {@link #NONE} with none. */
    public int left(long nowMs) {
        return nowMs - leftAt > FRESH_MS ? NONE : left;
    }

    /** How far down the corner starts at {@code nowMs}: under the lowest toast still fresh, or 0 with none. */
    public int drop(long nowMs) {
        return nowMs - at > FRESH_MS || bottom <= 0 ? 0 : bottom + GAP;
    }

    /**
     * Our toasts' box still fresh at {@code nowMs}, {@code {x1, y1, x2, y2}} in GUI pixels on a screen {@code guiWidth} wide: from the
     * leftmost toast's left edge to the screen's right, and from the top down to the lowest toast's bottom. Null with none. Jade's box at
     * the top centre slides clear of it where it fits beside it ({@link KeepOut#place}; 2026-11-21: First Structure's toast covered the
     * end of Jade's "Scaffold" box).
     */
    @Nullable
    public int[] box(long nowMs, int guiWidth) {
        int x = left(nowMs);
        int bottomNow = drop(nowMs);
        return x == NONE || bottomNow <= 0 ? null : new int[] {x, 0, guiWidth, bottomNow - GAP};
    }

    /** Forgets every toast, as on leaving a world. */
    public void reset() {
        at = Long.MIN_VALUE / 2;
        bottom = 0;
        leftAt = Long.MIN_VALUE / 2;
        left = NONE;
    }
}
