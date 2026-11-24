package com.voidreclaimer.client.screen;

import java.util.ArrayList;
import java.util.List;

/**
 * The lines under the Replicator's list that say where else a search found something: "1 more in Parts", one for each other category
 * with a match, and a click opens that category (the owner's answer of 2026-11-23, row n1123n-search-all-tabs). The search box looks
 * through the open category only, so "bio" on the Tools tab showed nothing with the Bio Engine one tab away. They stand in the room
 * the shown rows leave in the list's box, and a line with no room is left out: a list that fills its box has matches of its own.
 * Pure, for the unit test.
 */
final class SearchElsewhere {
    /** A text line's height, and the gap to the next. */
    static final int LINE = 9;
    static final int STEP = LINE + 2;
    /** Where the first line starts under an empty list: below "No known design here matches.", which stands 6 px down. */
    static final int UNDER_NO_MATCH = 6 + STEP;
    /** The gap between the last shown row and the first line. */
    static final int UNDER_ROWS = 3;

    private SearchElsewhere() {}

    /** One line: the category chip it opens, how many designs the search finds there, and its top, counted from the list's top. */
    record Line(int tab, int count, int y) {}

    /**
     * The lines for a list showing {@code shownRows} rows of {@code rowHeight}, in a box {@code visibleRows} rows high.
     * {@code counts} holds what the search finds in each category, by chip; the {@code open} one is the list itself and gets no line.
     */
    static List<Line> lines(int shownRows, int rowHeight, int visibleRows, int[] counts, int open) {
        List<Line> lines = new ArrayList<>();
        int y = shownRows == 0 ? UNDER_NO_MATCH : shownRows * rowHeight + UNDER_ROWS;
        for (int tab = 0; tab < counts.length; tab++) {
            if (tab == open || counts[tab] <= 0) {
                continue;
            }
            if (y + LINE > visibleRows * rowHeight) {
                break;
            }
            lines.add(new Line(tab, counts[tab], y));
            y += STEP;
        }
        return lines;
    }

    /** The line of {@code lines} under a pointer {@code x} px right of the lines' left edge and {@code y} px below the list's top, or null. */
    static Line at(List<Line> lines, int[] widths, double x, double y) {
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            if (x >= 0 && x < widths[i] && y >= line.y() && y < line.y() + LINE + 1) {
                return line;
            }
        }
        return null;
    }
}
