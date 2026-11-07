package com.voidreclaimer.client.hud;

/**
 * Where the pinned objective goes (docs/design/ui.md, "Objectives"): at the left edge, under the dust meter, and under the stack at the top
 * centre ({@link TopCentreLayer}) when that reaches this corner on a narrow screen. Pure, so {@code PinnedObjectiveLayoutTest} and
 * {@code HudSlotsTest} can check it.
 */
public final class PinnedObjectiveLayout {
    public static final int X = 4;
    /** The widest line; a longer one is cut with an ellipsis. */
    public static final int WIDTH = 150;
    /** It never sits higher than this, so it holds still on a wide screen as the lines at the top come and go. */
    public static final int CLEAR_OF_TOP = 32;
    static final int GAP = 4;
    public static final int LINE = 10;
    /** The title, the line with the numbers, then a 2 px bar. */
    public static final int HEIGHT = 2 * LINE + 2;

    private PinnedObjectiveLayout() {}

    /**
     * The top of the title, given where the dust meter ends (0 when it isn't shown) and where the stack at the top centre ends and starts
     * on the left (0 and the screen's width when it shows nothing). It goes under that stack when the two would meet side by side.
     */
    public static int y(int meterBottom, int centreBottom, int centreLeft) {
        int clear = CLEAR_OF_TOP;
        if (centreLeft < X + WIDTH + GAP) {
            clear = Math.max(clear, centreBottom);
        }
        return Math.max(meterBottom, clear) + GAP;
    }

    /** How many of {@link #WIDTH}'s pixels the bar fills for {@code share} (0 to 1). */
    public static int filled(float share) {
        return Math.round(WIDTH * Math.min(1f, Math.max(0f, share)));
    }
}
