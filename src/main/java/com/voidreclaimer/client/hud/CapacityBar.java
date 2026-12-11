package com.voidreclaimer.client.hud;

/**
 * The body's inventory capacity bar (the UI redo's step 16, SE's capacity bar over the toolbar; the owner's answer n1211l-q-capacity-bar):
 * in vanilla's experience bar slot, just over the hotbar, it fills with the share of the body's open inventory slots that hold something, and
 * turns red from {@link #RED_PERCENT}% ({@link CapacityBarLayer}). Pure, so {@code CapacityBarTest} checks it.
 */
public final class CapacityBar {
    /** Vanilla's experience bar: as wide as the hotbar, 5 px tall, 29 px over the screen's bottom. */
    public static final int WIDTH = 182;
    public static final int HEIGHT = 5;
    public static final int ABOVE_BOTTOM = 29;
    /** From this share of the open slots in use the bar is red. */
    public static final int RED_PERCENT = 90;

    private CapacityBar() {}

    /** How many of the bar's {@link #WIDTH} pixels are lit for {@code used} slots of {@code open}: none for none, all only when full. */
    public static int filled(int used, int open) {
        if (open <= 0 || used <= 0) {
            return 0;
        }
        if (used >= open) {
            return WIDTH;
        }
        return Math.clamp((long) used * WIDTH / open, 1, WIDTH - 1);
    }

    /** Whether the bar is red: {@code used} of {@code open} slots is {@link #RED_PERCENT}% or more. */
    public static boolean red(int used, int open) {
        return open > 0 && used * 100L >= (long) open * RED_PERCENT;
    }
}
