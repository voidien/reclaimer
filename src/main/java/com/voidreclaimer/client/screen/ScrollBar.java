package com.voidreclaimer.client.screen;

import net.minecraft.util.Mth;

/**
 * A list's scroll bar (docs/design/ui.md, "Scroll bars"): a track {@code height} px tall from {@code top}, for a list showing {@code visible}
 * of its {@code total} rows. The thumb's size shows how much is in view and its place how far down. Pure, so {@code ScrollBarTest} can
 * check it; {@link Kit#scrollBar} draws it.
 */
public record ScrollBar(int top, int height, int visible, int total) {
    /** The shortest thumb, so a long list's thumb is still easy to grab. */
    public static final int MIN_THUMB = 8;

    /** Whether the list is longer than its box; a list that fits has no bar. */
    public boolean needed() {
        return total > visible;
    }

    /** The highest scroll offset: the last rows at the bottom of the box. */
    public int furthest() {
        return Math.max(0, total - visible);
    }

    public int thumbHeight() {
        if (!needed()) {
            return height;
        }
        return Mth.clamp(Math.round((float) height * visible / total), Math.min(MIN_THUMB, height), height);
    }

    /** Where the thumb starts for scroll offset {@code offset}. */
    public int thumbTop(int offset) {
        int furthest = furthest();
        if (furthest == 0) {
            return top;
        }
        return top + Math.round((float) (height - thumbHeight()) * Mth.clamp(offset, 0, furthest) / furthest);
    }

    /** Whether a mouse height falls on the thumb at {@code offset}. */
    public boolean onThumb(double mouseY, int offset) {
        int thumbTop = thumbTop(offset);
        return mouseY >= thumbTop && mouseY < thumbTop + thumbHeight();
    }

    /**
     * The scroll offset that puts the thumb under the mouse, {@code grab} px below the thumb's top: where it was grabbed while dragging,
     * or half the thumb for a click on the track.
     */
    public int offsetAt(double mouseY, double grab) {
        int furthest = furthest();
        int travel = height - thumbHeight();
        if (furthest == 0 || travel <= 0) {
            return 0;
        }
        return Mth.clamp((int) Math.round((mouseY - grab - top) * furthest / travel), 0, furthest);
    }
}
