package com.voidreclaimer.client.hud;

/**
 * How far to shrink another mod's box (Jade's, Create's goggles) that takes too much of a small screen (docs/design/ui.md, "HUD slots").
 * The font is a pixel font, so only whole steps of the GUI scale stay sharp: at GUI scale 3 a box can be drawn as at 2 or 1, at 2 as at 1,
 * and at 1 there is nothing smaller. Pure.
 */
final class OverlayFit {
    /** A box may take this much of the GUI's width before it shrinks. */
    static final float MAX_WIDTH = 0.5f;
    /** And this much of its height. */
    static final float MAX_HEIGHT = 1f / 3f;

    private OverlayFit() {}

    /**
     * The factor for a box {@code w} by {@code h} on a GUI {@code guiWidth} by {@code guiHeight} at GUI scale {@code guiScale}: 1 when it
     * fits or the scale is 1, else the biggest {@code k / guiScale} (k whole, under the scale) at which it fits, and {@code 1 / guiScale}
     * when none does.
     */
    static float factor(int guiScale, int w, int h, int guiWidth, int guiHeight) {
        for (int k = guiScale; k > 1; k--) {
            float f = (float) k / guiScale;
            if (w * f <= guiWidth * MAX_WIDTH && h * f <= guiHeight * MAX_HEIGHT) {
                return f;
            }
        }
        return guiScale > 1 ? 1f / guiScale : 1f;
    }

    /**
     * The factor for a box whose size is not known (Create's goggles tooltip), from the GUI's size alone: the same steps, down to the
     * step at which a box {@code typicalWidth} wide would fit.
     */
    static float factorFor(int guiScale, int typicalWidth, int guiWidth) {
        return factor(guiScale, typicalWidth, 0, guiWidth, 1);
    }
}
