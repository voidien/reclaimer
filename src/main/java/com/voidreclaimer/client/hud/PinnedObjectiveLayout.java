package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.CutLines;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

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
    /**
     * The line with the numbers takes up to this many lines: a longer one wraps at a space, and only what is still left after that is cut
     * (first-hour pass, 2026-11-21: Starship's "0 of 4 items made; next: Cool..." had lost the name of the item to make).
     */
    public static final int MOST_LINES = 2;
    /** The progress bar's height (the UI redo's audit: 3 px, as the warning band's G-force bar; it was 2). */
    public static final int BAR = 3;
    /** A folded hint's line (sat-card-fold, 2026-12-20): its text's top this far under the bar, so its plate keeps a pixel off the objective's. */
    public static final int FOLD_GAP = HudPlate.PAD + 1;
    /** The folded line's text, the font's 8 px. */
    public static final int FOLD_TEXT = 8;
    /** What a folded hint's line adds under the bar, its plate's foot included. */
    public static final int FOLD = FOLD_GAP + FOLD_TEXT + HudPlate.PAD;
    /**
     * The title, the line with the numbers on up to {@link #MOST_LINES} lines, then the bar: the most it takes. Its plate reaches a
     * {@link HudPlate#PAD} past the text on the top and sides only; the bar is its foot, so the body's cluster loses no room to it. A
     * folded hint's line adds {@link #FOLD} under it for as long as it shows, as a warning does: the body's cluster reads the foot as
     * drawn, so on the smallest GUI its top pieces wait meanwhile ({@code HudSlots.fitting}).
     */
    public static final int HEIGHT = (1 + MOST_LINES) * LINE + BAR;

    private PinnedObjectiveLayout() {}

    /**
     * The top of the title, given where the stack at the top centre ends and starts on the left (0 and the screen's width when it shows
     * nothing). It goes under that stack when the two would meet side by side. (It sat under the dust meter until the meter joined the
     * body's cluster in the UI redo.)
     */
    public static int y(int centreBottom, int centreLeft) {
        int clear = CLEAR_OF_TOP;
        if (centreLeft < X + WIDTH + GAP) {
            clear = Math.max(clear, centreBottom);
        }
        return clear + GAP;
    }

    /**
     * {@code text} in lines of at most {@link #WIDTH} pixels, as {@code width} measures a string: whole on one line when it fits, else broken
     * at the last space that fits, up to {@link #MOST_LINES} lines, the last cut with "..." when more is left ({@link CutLines#fit}). A word
     * too wide for a line by itself is cut there.
     */
    public static List<String> lines(ToIntFunction<String> width, String text) {
        List<String> lines = new ArrayList<>();
        String rest = text.strip();
        while (lines.size() < MOST_LINES - 1 && width.applyAsInt(rest) > WIDTH) {
            int at = lastBreak(width, rest);
            if (at <= 0) {
                break;
            }
            lines.add(rest.substring(0, at).stripTrailing());
            rest = rest.substring(at).strip();
        }
        lines.add(CutLines.fit(width, rest, WIDTH));
        return lines;
    }

    /** Where the last space that leaves a start of {@code text} no wider than {@link #WIDTH} is, or -1. */
    private static int lastBreak(ToIntFunction<String> width, String text) {
        int found = -1;
        for (int at = text.indexOf(' '); at > 0; at = text.indexOf(' ', at + 1)) {
            if (width.applyAsInt(text.substring(0, at).stripTrailing()) > WIDTH) {
                break;
            }
            found = at;
        }
        return found;
    }

    /** How many of {@link #WIDTH}'s pixels the bar fills for {@code share} (0 to 1). */
    public static int filled(float share) {
        return Math.round(WIDTH * Math.min(1f, Math.max(0f, share)));
    }
}
