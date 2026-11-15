package com.voidreclaimer.client.screen;

/**
 * How a label fits a button (the owner's answer of 2026-11-15): whole at full size when it fits; else shrunk until it fits,
 * down to {@link #SMALLEST} of its size; and past that drawn at {@link #SMALLEST}, cut with "..." to the room it has there.
 * Pure math, so the unit test reaches it; {@link KitButton} draws it.
 *
 * @param scale the size it is drawn at, 1 for full size
 * @param textRoom how wide the label may be at full size before the scale: its own width when it fits, the room left at
 *     {@link #SMALLEST} when it is cut
 * @param cut whether the label must be cut with "..." to {@code textRoom}
 */
public record LabelFit(float scale, int textRoom, boolean cut) {
    public static final float SMALLEST = 0.75f;

    /** A label {@code width} px wide at full size, in a button with {@code room} px inside its edges. */
    public static LabelFit of(int width, int room) {
        if (width <= room) {
            return new LabelFit(1f, width, false);
        }
        float scale = room <= 0 ? 0f : (float) room / width;
        if (scale >= SMALLEST) {
            return new LabelFit(scale, width, false);
        }
        return new LabelFit(SMALLEST, Math.max(0, (int) Math.floor(room / SMALLEST)), true);
    }
}
