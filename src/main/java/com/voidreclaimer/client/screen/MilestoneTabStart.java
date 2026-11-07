package com.voidreclaimer.client.screen;

import net.minecraft.util.Mth;

/**
 * Where the milestone tab of the Advancements screen opens (UI fix, 2026-11-07). Vanilla centres a tab on its whole tree, and ours is a
 * long trunk in the order of play, so it opened on empty space with its start out of view. Ours opens with its root at the left edge
 * (as far left as vanilla lets a tab scroll), and halfway down when the tree is taller than the view. Vanilla clamps a scroll to 0 or
 * less, so a value past that would jump at the first drag. Pure arithmetic in vanilla's units: a tab's inner
 * view is {@link #VIEW_WIDTH} by {@link #VIEW_HEIGHT}, and a widget's box is {@link #WIDGET_WIDTH} by {@link #WIDGET_HEIGHT}.
 */
public final class MilestoneTabStart {
    public static final int VIEW_WIDTH = 234;
    public static final int VIEW_HEIGHT = 113;
    static final int WIDGET_WIDTH = 28;
    static final int WIDGET_HEIGHT = 27;

    private MilestoneTabStart() {}

    /** The horizontal scroll that puts the root at the left; vanilla's centre when the whole tree fits. */
    public static double scrollX(int rootX, int minX, int maxX) {
        if (maxX - minX <= VIEW_WIDTH) {
            return VIEW_WIDTH / 2 - (maxX + minX) / 2;
        }
        return Mth.clamp(-rootX, -(maxX - VIEW_WIDTH), 0);
    }

    /** The vertical scroll that puts the root halfway down, as far as the tree allows; vanilla's centre when the whole tree fits. */
    public static double scrollY(int rootY, int minY, int maxY) {
        if (maxY - minY <= VIEW_HEIGHT) {
            return VIEW_HEIGHT / 2 - (maxY + minY) / 2;
        }
        return Mth.clamp(VIEW_HEIGHT / 2 - rootY - WIDGET_HEIGHT / 2, -(maxY - VIEW_HEIGHT), 0);
    }
}
