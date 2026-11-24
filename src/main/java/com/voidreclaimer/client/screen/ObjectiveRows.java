package com.voidreclaimer.client.screen;

/**
 * Where the Journal's objectives stand in their box: each its title and how far, its numbers, its hint, then its bar, 35 pixels a row,
 * three to the box. The first objective is the one being worked on, and its hint has two lines where one would cut it (the owner's
 * answer of 2026-11-24, Running page row n1124d-journal-hint-cut: the Starship hint ended at "mine a rock for ..."). The box is no
 * taller for it: with three objectives the last then shows no hint line (it is whole in its tooltip), so the three still end where
 * they did.
 *
 * @param count      how many objectives are shown
 * @param firstLines the lines the first one's hint is drawn on: 1 or 2
 */
public record ObjectiveRows(int count, int firstLines) {
    /** A row: title, numbers, one hint line, the bar and its gap. */
    public static final int ROW = 35;
    /** A line of text. */
    public static final int LINE = 10;
    /** The objectives the box holds. */
    public static final int MOST = 3;

    /** The rows for {@code count} objectives, the first one's hint splitting into {@code hintLines} lines at the box's width. */
    public static ObjectiveRows of(int count, int hintLines) {
        return new ObjectiveRows(count, hintLines >= 2 ? 2 : 1);
    }

    /** The top of row {@code index}, from the box's own top. */
    public int top(int index) {
        return index * ROW + (index > 0 ? (firstLines - 1) * LINE : 0);
    }

    /** The hint lines row {@code index} shows: two for the first where it needs them, none for the last of a full box then, else one. */
    public int hintLines(int index) {
        if (index == 0) {
            return firstLines;
        }
        return firstLines == 2 && count >= MOST && index == count - 1 ? 0 : 1;
    }

    /** Where row {@code index}'s bar is, from the row's own top: under its last line. */
    public int bar(int index) {
        return 2 * LINE + hintLines(index) * LINE;
    }

    /** The bottom of the last row's bar, from the box's top: the same whether the first hint has one line or two, in a full box. */
    public int bottom() {
        return count == 0 ? 0 : top(count - 1) + bar(count - 1) + 3;
    }
}
