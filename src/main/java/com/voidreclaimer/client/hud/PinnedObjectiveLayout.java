package com.voidreclaimer.client.hud;

/**
 * Where the pinned objective goes (docs/design/ui.md, "Objectives"): at the left edge, under the dust meter and below the lines centred at
 * the top of the screen, which reach this corner on a narrow screen. Pure, so {@code PinnedObjectiveLayoutTest} can check it.
 */
public final class PinnedObjectiveLayout {
    public static final int X = 4;
    /** The widest line; a longer one is cut with an ellipsis. */
    public static final int WIDTH = 150;
    /** Below the weather line (from 4) and the Dust Sensor panel (6 to 31), both centred at the top. */
    public static final int CLEAR_OF_TOP = 32;
    static final int GAP = 4;
    public static final int LINE = 10;
    /** The title, the line with the numbers, then a 2 px bar. */
    public static final int HEIGHT = 2 * LINE + 2;

    private PinnedObjectiveLayout() {}

    /** The top of the title, given where the dust meter ends (0 when it isn't shown). */
    public static int y(int meterBottom) {
        return Math.max(meterBottom, CLEAR_OF_TOP) + GAP;
    }

    /** How many of {@link #WIDTH}'s pixels the bar fills for {@code share} (0 to 1). */
    public static int filled(float share) {
        return Math.round(WIDTH * Math.min(1f, Math.max(0f, share)));
    }
}
