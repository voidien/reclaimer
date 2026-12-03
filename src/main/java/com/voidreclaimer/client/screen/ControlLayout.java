package com.voidreclaimer.client.screen;

import com.voidreclaimer.link.FarScreenRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Where the Control tab ({@link ControlScreen}) puts things, for a panel whose top left corner is at {@code left, top} on the screen: the
 * one tab bar on top, a pane under it with the REMOTE header and the rows of the far screens list, a scroll bar on the pane's right. Pure,
 * so {@code ControlLayoutTest} checks what fits, the scroll, which row the mouse is on, the rows' order and which line an unread or empty
 * list shows.
 */
public record ControlLayout(int left, int top) {
    /** The panel's size: the Inventory's ({@link BodyInventoryScreen}), so the tab bar stays put when the tab changes. */
    public static final int WIDTH = BodyInventoryScreen.WIDTH;
    public static final int HEIGHT = BodyInventoryScreen.HEIGHT;
    /** The pane round the list: 4 px under the tab bar, 6 px inside the panel's other edges, as the Inventory's panes. */
    static final int PANE_LEFT = 6;
    static final int PANE_TOP = AiTabs.TOP + AiTabs.HEIGHT + 4;
    static final int PANE_RIGHT = WIDTH - 6;
    static final int PANE_BOTTOM = HEIGHT - 6;
    /** What the pane holds starts this far inside its edge. */
    static final int INSIDE = 3;
    static final int HEADER_Y = PANE_TOP + INSIDE;
    static final int ROWS_TOP = HEADER_Y + PaneHeader.HEIGHT + 2;
    static final int ROWS_BOTTOM = PANE_BOTTOM - INSIDE;
    /** A row: a 16 px icon with 2 px round it, and one line of text beside it. */
    static final int ROW_HEIGHT = 20;
    static final int ROW_LEFT = PANE_LEFT + INSIDE;
    /** The scroll bar's left edge, inside the pane's right; the rows end 2 px before it, so they keep one width with or without it. */
    static final int BAR_X = PANE_RIGHT - INSIDE - Kit.SCROLL_BAR;
    static final int ROW_RIGHT = BAR_X - 2;
    static final int ICON_X = ROW_LEFT + 2;
    static final int TEXT_X = ICON_X + 16 + 4;
    /** The text's room in a row, from {@link #TEXT_X} to 3 px before the row ends. */
    static final int TEXT_ROOM = ROW_RIGHT - 3 - TEXT_X;

    /** The panel centred on a screen {@code screenWidth} by {@code screenHeight} GUI px, as the Inventory's is. */
    public static ControlLayout centred(int screenWidth, int screenHeight) {
        return new ControlLayout((screenWidth - WIDTH) / 2, (screenHeight - HEIGHT) / 2);
    }

    /** How many rows the pane shows at once. */
    public static int rowsThatFit() {
        return (ROWS_BOTTOM - ROWS_TOP) / ROW_HEIGHT;
    }

    /** {@code scroll} held between the top and the furthest offset that still fills the pane, for a list of {@code total} rows. */
    public static int clampScroll(int scroll, int total) {
        return Mth.clamp(scroll, 0, Math.max(0, total - rowsThatFit()));
    }

    /** The top of the {@code shown}th row in view, on the screen. */
    public int rowY(int shown) {
        return top + ROWS_TOP + shown * ROW_HEIGHT;
    }

    /** The scroll bar for a list of {@code total} rows: the rows' column is its track. */
    public ScrollBar bar(int total) {
        return new ScrollBar(top + ROWS_TOP, rowsThatFit() * ROW_HEIGHT, rowsThatFit(), total);
    }

    /** Whether the mouse is on the scroll bar's track. */
    public boolean onBar(double mouseX, double mouseY) {
        int x = left + BAR_X;
        return mouseX >= x && mouseX < x + Kit.SCROLL_BAR && mouseY >= top + ROWS_TOP && mouseY < top + ROWS_TOP + rowsThatFit() * ROW_HEIGHT;
    }

    /** The index in the list of the row under the mouse, scrolled by {@code scroll}, or -1 off every row (a row past the list's end too). */
    public int rowAt(double mouseX, double mouseY, int scroll, int total) {
        if (mouseX < left + ROW_LEFT || mouseX >= left + ROW_RIGHT || mouseY < top + ROWS_TOP) {
            return -1;
        }
        int shown = (int) Math.floor((mouseY - top - ROWS_TOP) / ROW_HEIGHT);
        if (shown >= rowsThatFit()) {
            return -1;
        }
        int index = clampScroll(scroll, total) + shown;
        return index < total ? index : -1;
    }

    /**
     * The rows in the order the tab lists them: the ones that open now first, then the nearest; rows in another dimension or not loaded,
     * which have no distance, after the ones here. Rows equal by both keep the server's order.
     */
    public static List<FarScreenRow> order(List<FarScreenRow> rows) {
        List<FarScreenRow> sorted = new ArrayList<>(rows);
        // List.sort is stable: equal rows keep the order they came in.
        sorted.sort(Comparator.comparing((FarScreenRow row) -> !row.ready()).thenComparing(row -> !row.sameDimension())
                .thenComparingDouble(row -> row.sameDimension() ? row.distance() : 0));
        return sorted;
    }

    /** The line the pane shows in place of rows: "Reading your network..." before the answer, how a machine joins when it is empty, else none. */
    @Nullable
    public static Component message(@Nullable List<FarScreenRow> rows) {
        if (rows == null) {
            return Component.translatable("screen.void_reclaimer.control.reading");
        }
        return rows.isEmpty() ? FarRowText.empty() : null;
    }

    /** What becomes of a far screens list answer, by what is open as it comes ({@link #answer}). */
    public enum Answer {
        /** The Control tab is open: its rows. */
        CONTROL,
        /** Over the game or the far screens list, with no Control tab's ask owed: the far screens list opens on it. */
        LIST,
        /** Anything else: dropped, so a late answer never closes a screen opened since, nor opens the list after the tab closed. */
        DROPPED
    }

    /**
     * Where an answer goes: to an open Control tab; else, while the tab's ask is still {@code owed} (it closed before its answer came), nowhere;
     * else to the far screens list when {@code overGameOrList}.
     */
    public static Answer answer(boolean controlOpen, boolean owed, boolean overGameOrList) {
        if (controlOpen) {
            return Answer.CONTROL;
        }
        return !owed && overGameOrList ? Answer.LIST : Answer.DROPPED;
    }
}
