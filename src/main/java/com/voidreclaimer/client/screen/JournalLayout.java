package com.voidreclaimer.client.screen;

import java.util.List;

/**
 * Where the Codex's Journal puts things (the UI redo, plan step 3, "the Codex and the Journal"; docs/design/ui.md, "Redo (2026-12)"). In the
 * wide panel ({@link ProductionLayout#WIDE_WIDTH}), two zones of its own: the objectives down the whole left, under their header, so the
 * third keeps its hint; on the right the journal's list, one kind at a time under chips (Logs, Hints, Systems), over the open entry's
 * title and text. In the narrow panel, the two columns it always had, inside the Replicator's two-column panes: the objectives over the
 * list on the left, the text on the right. Every x is from the panel's left and every y from its top. Plain numbers, so a unit test checks
 * that nothing overlaps or leaves its pane.
 *
 * @param wide           whether this is the two-zone layout, with the kind chips
 * @param objectivesX    the objectives' left
 * @param objectivesTop  the first objective's top
 * @param objectivesWidth their width
 * @param objectivesBottom where their room ends
 * @param headerY        the objectives' header's top, or -1 with none
 * @param chipsY         the kind chips' top, or -1 with none
 * @param chipsX         the first chip's left
 * @param chipsWidth     the chips' row's width
 * @param listX          the list's left
 * @param listTop        its first row's top
 * @param listWidth      its width
 * @param rows           how many rows it shows
 * @param barGap         the gap right of the list that holds its scroll bar
 * @param textX          the open entry's left
 * @param textTop        its title's top
 * @param textWidth      its text's width, less its scroll bar and a gap
 * @param textBottom     where its text ends
 */
public record JournalLayout(boolean wide, int objectivesX, int objectivesTop, int objectivesWidth, int objectivesBottom, int headerY,
                            int chipsY, int chipsX, int chipsWidth, int listX, int listTop, int listWidth, int rows, int barGap, int textX,
                            int textTop, int textWidth, int textBottom) {
    /** A list row's height. */
    public static final int ROW = 12;
    /** A chip's height, as the Codex's own chips. */
    public static final int CHIP = AiTabs.ROW_HEIGHT;
    /** The panes' top and bottom, as the Replicator's. */
    static final int PANES_TOP = 38;

    /** The layout for the panel {@code production} chose. */
    public static JournalLayout of(ProductionLayout production) {
        return production.wide() ? twoZones() : twoColumns(production.panelWidth());
    }

    /** The two columns the Journal had, in the Replicator's two-column panes: objectives over the list, the text on the right. */
    public static JournalLayout twoColumns(int panelWidth) {
        int listWidth = 190;
        int textX = listWidth + 18;
        return new JournalLayout(false, 10, 42, listWidth - 8, 38 + 5 * ProductionLayout.ROW, -1, -1, 0, 0, 6,
                38 + 5 * ProductionLayout.ROW + 4 + 3, listWidth, 4, 8, textX, 42, panelWidth - listWidth - 28 - Kit.SCROLL_BAR - 2,
                ProductionLayout.PANES_BOTTOM);
    }

    /** Two zones: the objectives down the left, the chips, list and open entry on the right. */
    public static JournalLayout twoZones() {
        int panel = ProductionLayout.WIDE_WIDTH;
        int leftPane = 184;
        int right = 6 + leftPane + 6;
        int inner = right + 4;
        int innerWidth = panel - 6 - 4 - inner;
        int headerY = PANES_TOP + 3;
        int chipsY = PANES_TOP + 3;
        int listTop = chipsY + CHIP + 3;
        int rows = 5;
        int barGap = 6;
        int textTop = listTop + rows * ROW + 6;
        return new JournalLayout(true, 10, headerY + PaneHeader.HEIGHT + 3, leftPane - 8, ProductionLayout.PANES_BOTTOM - 2, headerY, chipsY,
                inner, innerWidth, inner, listTop, innerWidth - barGap, rows, barGap, inner, textTop, innerWidth - Kit.SCROLL_BAR - 2,
                ProductionLayout.PANES_BOTTOM - 2);
    }

    /** Each of {@code count} chips' width when they share a row {@code room} wide, {@link AiTabs#GAP} apart. */
    public static int chipWidth(int room, int count) {
        return Math.max(1, (room + AiTabs.GAP) / Math.max(1, count) - AiTabs.GAP);
    }

    /** The list's bottom: its rows end here. */
    public int listBottom() {
        return listTop + rows * ROW;
    }

    /** The open entry's scroll bar's left: right of its text, with a gap. */
    public int textBarX() {
        return textX + textWidth + 2;
    }

    /** The list's scroll bar's left, in the middle of the gap right of it. */
    public int listBarX() {
        return listX + listWidth + (barGap - Kit.SCROLL_BAR) / 2;
    }

    /** Whether a point is over the open entry's text rather than the list: right of the list's column, or under the list in the wide layout. */
    public boolean overText(double x, double y) {
        return wide ? y >= textTop - 3 : x >= listX + listWidth + 6;
    }

    /** The panes drawn behind it, each {x0, y0, x1, y1}: the Replicator's two columns' in the narrow layout, its own two zones' in the wide. */
    public List<int[]> panes(int panelWidth) {
        if (!wide) {
            ProductionLayout narrow = ProductionLayout.twoColumns();
            return List.of(new int[] {narrow.listX(), narrow.listTop(), narrow.listX() + narrow.listWidth(), narrow.listBottom()},
                    new int[] {narrow.detailX(), narrow.detailTop(), narrow.detailX() + narrow.detailWidth(), narrow.detailBottom()},
                    new int[] {narrow.rightX(), PANES_TOP, panelWidth - 6, ProductionLayout.PANES_BOTTOM});
        }
        return List.of(new int[] {6, PANES_TOP, objectivesX + objectivesWidth + 4, ProductionLayout.PANES_BOTTOM},
                new int[] {listX - 4, PANES_TOP, panelWidth - 6, ProductionLayout.PANES_BOTTOM});
    }
}
