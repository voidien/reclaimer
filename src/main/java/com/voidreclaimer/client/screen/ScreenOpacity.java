package com.voidreclaimer.client.screen;

/**
 * How solid our see-through screens are (the UI redo, row n1202k-ui-backdrop): the client config's {@code hud.screenOpacityPercent},
 * 80 by default, sets the alpha of a kit 3 panel's middle and its panes ({@link Kit#panel}, {@link Kit#pane}). Items, text and the
 * selection stay solid whatever it says. Plain arithmetic, no game classes, so unit tests use it as it is.
 */
public final class ScreenOpacity {
    /** The default: a panel 80% solid, so the world shows through a little. */
    public static final int DEFAULT_PERCENT = 80;

    private ScreenOpacity() {}

    /** {@code rgb} (its own alpha ignored) at {@code percent} solid, 0 (clear) to 100 (solid), outside that range clamped. */
    public static int of(int rgb, int percent) {
        int share = Math.max(0, Math.min(100, percent));
        int alpha = (int) Math.round(255 * share / 100.0);
        return alpha << 24 | rgb & 0xFFFFFF;
    }
}
