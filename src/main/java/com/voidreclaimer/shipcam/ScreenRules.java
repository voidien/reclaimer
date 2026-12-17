package com.voidreclaimer.shipcam;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * How Video Screens join into one picture (ship cameras PR 4, {@code cam-screen}; the plan's {@code cam-screen-size}), with no game in
 * it (unit-tested in {@code ScreenRulesTest}). A joined screen is a rectangle of screens in one plane, at most {@link #MOST_WIDE} by
 * {@link #MOST_HIGH}, in the plane's own cells: a cell's column counts to the right as a viewer in front of the screens sees it, its row
 * counts toward the picture's up edge ({@link ScreenPlane}: up on a wall, the screen's facing on a floor or a ceiling). Each screen keeps its rectangle and its own place in it ({@link VideoScreenBlockEntity}), as a CC: Tweaked monitor does.
 *
 * <p>A screen placed by a player joins the rectangle beside it when the two make one rectangle within the cap ({@link #merge}), again and
 * again while one does. A screen that goes leaves the rest of its rectangle cut into the fewest rectangles the greedy cut of
 * {@link #pieces} gives, each keeping the feed.
 */
public final class ScreenRules {
    /** The most screens a joined screen is wide. */
    public static final int MOST_WIDE = 8;
    /** The most screens a joined screen is high. */
    public static final int MOST_HIGH = 6;

    private ScreenRules() {}

    /**
     * A rectangle of screens in the plane's cells: its bottom-left cell ({@code column}, {@code row}) and its size.
     *
     * @param column the column of its left edge
     * @param row    the row of its bottom edge
     * @param wide   how many screens wide, at least 1
     * @param high   how many screens high, at least 1
     */
    public record Rect(int column, int row, int wide, int high) {
        /** How many screens it holds. */
        public int area() {
            return wide * high;
        }

        /** Whether the cell ({@code column}, {@code row}) is in it. */
        public boolean holds(int column, int row) {
            return column >= this.column && column < this.column + wide && row >= this.row && row < this.row + high;
        }

        /** Every cell in it, bottom row first, left to right: {column, row} pairs. */
        public List<int[]> cells() {
            List<int[]> cells = new ArrayList<>(area());
            for (int r = row; r < row + high; r++) {
                for (int c = column; c < column + wide; c++) {
                    cells.add(new int[] {c, r});
                }
            }
            return cells;
        }
    }

    /** Whether a rectangle fits the cap: at least one screen, at most {@link #MOST_WIDE} by {@link #MOST_HIGH}. */
    public static boolean fits(Rect rect) {
        return rect.wide() >= 1 && rect.high() >= 1 && rect.wide() <= MOST_WIDE && rect.high() <= MOST_HIGH;
    }

    /**
     * The one rectangle {@code a} and {@code b} make together, or null when they do not make one, or it would pass the cap: two rectangles
     * join only side by side along a whole edge (the same rows, touching left and right, or the same columns, touching above and below).
     */
    public static Rect merge(Rect a, Rect b) {
        Rect joined = null;
        if (a.row() == b.row() && a.high() == b.high()
                && (a.column() + a.wide() == b.column() || b.column() + b.wide() == a.column())) {
            joined = new Rect(Math.min(a.column(), b.column()), a.row(), a.wide() + b.wide(), a.high());
        } else if (a.column() == b.column() && a.wide() == b.wide()
                && (a.row() + a.high() == b.row() || b.row() + b.high() == a.row())) {
            joined = new Rect(a.column(), Math.min(a.row(), b.row()), a.wide(), a.high() + b.high());
        }
        return joined != null && fits(joined) ? joined : null;
    }

    /**
     * The rectangles the screens of {@code rect} still standing ({@code standing}, cells as {@link #key} gives) are cut into: from the
     * bottom-left screen not yet taken, as wide as the row runs, then as high as every row above runs as wide; and again from the next.
     * Cells of {@code standing} outside {@code rect} are left out. The same screens always give the same cut.
     */
    public static List<Rect> pieces(Rect rect, Set<Long> standing) {
        boolean[][] taken = new boolean[rect.wide()][rect.high()];
        List<Rect> pieces = new ArrayList<>();
        for (int r = 0; r < rect.high(); r++) {
            for (int c = 0; c < rect.wide(); c++) {
                if (taken[c][r] || !standing.contains(key(rect.column() + c, rect.row() + r))) {
                    continue;
                }
                int wide = 1;
                while (c + wide < rect.wide() && !taken[c + wide][r] && standing.contains(key(rect.column() + c + wide, rect.row() + r))) {
                    wide++;
                }
                int high = 1;
                while (r + high < rect.high() && rowFree(rect, standing, taken, c, r + high, wide)) {
                    high++;
                }
                for (int dc = 0; dc < wide; dc++) {
                    for (int dr = 0; dr < high; dr++) {
                        taken[c + dc][r + dr] = true;
                    }
                }
                pieces.add(new Rect(rect.column() + c, rect.row() + r, wide, high));
            }
        }
        return pieces;
    }

    private static boolean rowFree(Rect rect, Set<Long> standing, boolean[][] taken, int c, int r, int wide) {
        for (int dc = 0; dc < wide; dc++) {
            if (taken[c + dc][r] || !standing.contains(key(rect.column() + c + dc, rect.row() + r))) {
                return false;
            }
        }
        return true;
    }

    /** A cell as one number, for {@link #pieces}. */
    public static long key(int column, int row) {
        return ((long) column << 32) | (row & 0xFFFFFFFFL);
    }

    /**
     * The feed of two screens that join, of {@code areaA} and {@code areaB} screens: the one that has a feed; with both, the bigger one's;
     * the same size, {@code feedA}'s. {@link CameraRules#NO_ID} is no feed.
     */
    public static int joinedFeed(int feedA, int areaA, int feedB, int areaB) {
        if (feedA == CameraRules.NO_ID) {
            return feedB;
        }
        if (feedB == CameraRules.NO_ID) {
            return feedA;
        }
        return areaB > areaA ? feedB : feedA;
    }

    /** The feed a script's or a card's {@code asked} id gives: itself, or no feed for 0 or below (a script's way to clear it). */
    public static int feed(int asked) {
        return Math.max(asked, CameraRules.NO_ID);
    }
}
