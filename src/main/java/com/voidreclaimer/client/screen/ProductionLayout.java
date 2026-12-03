package com.voidreclaimer.client.screen;

/**
 * Where the Replicator's recipe view puts things (the UI redo, step 6, row n1202k-ui-production; docs/design/ui.md, "Redo (2026-12)").
 * In a window wide enough, SE's Production layout in three zones: the search and the list on the left, what the chosen design needs and
 * says in the middle, the queue and the output on the right. Else the two columns the screen had before, at the same places. Every x is
 * from the panel's left and every y from its top. Plain numbers, so a unit test checks that nothing overlaps or leaves the panel.
 *
 * @param panelWidth the panel's width (its height stays {@link #HEIGHT})
 * @param listX the recipe list's left
 * @param listTop the first row's top
 * @param listWidth the list's width
 * @param rows how many rows the list shows
 * @param barGap the gap right of the list that holds its scroll bar
 * @param detailX the detail pane's left
 * @param detailTop the detail pane's top
 * @param detailWidth the detail pane's width
 * @param rightX the queue and output column's left
 * @param rightWidth its width
 * @param searchX the search box's left
 * @param searchY its top
 * @param searchWidth its width
 * @param replicateX the Replicate button's left (at the bottom row)
 * @param replicateWidth its width
 * @param dustX the "Dust only" switch's left, right of Replicate
 * @param dustWidth its width
 * @param wide whether this is the three-zone layout
 */
public record ProductionLayout(int panelWidth, int listX, int listTop, int listWidth, int rows, int barGap, int detailX, int detailTop,
                               int detailWidth, int rightX, int rightWidth, int searchX, int searchY, int searchWidth, int replicateX,
                               int replicateWidth, int dustX, int dustWidth, boolean wide) {
    /** The panel's height, both layouts: it fits a 720p window at GUI scale 3 (240 tall). */
    public static final int HEIGHT = 236;
    /** A recipe row's height. */
    public static final int ROW = 22;
    public static final int NARROW_WIDTH = 320;
    public static final int WIDE_WIDTH = 420;
    /** Room a recipe viewer (JEI) keeps on each side of the panel before the wide layout is used. */
    static final int VIEWER_ROOM = 80;
    /** The panes' bottom: the bottom row of buttons and the search sit under it. */
    public static final int PANES_BOTTOM = HEIGHT - 28;
    /** The bottom row's top. */
    public static final int BUTTONS_TOP = HEIGHT - 24;

    /** The layout for a screen {@code screenWidth} GUI px wide: three zones when the wide panel and a viewer's room each side fit. */
    public static ProductionLayout of(int screenWidth, int screenHeight) {
        return screenWidth >= WIDE_WIDTH + 2 * VIEWER_ROOM ? threeZones() : twoColumns();
    }

    /** The two columns the screen had before the redo, at the same places: list over detail on the left, queue and output on the right. */
    public static ProductionLayout twoColumns() {
        int listWidth = 190;
        int searchX = 6 + 90 + 5;
        return new ProductionLayout(NARROW_WIDTH, 6, 38, listWidth, 5, 8, 6, 38 + 5 * ROW + 4, listWidth, listWidth + 14, 110, searchX,
                HEIGHT - 21, listWidth + 14 - 5 - searchX, 6, 58, 66, 30, false);
    }

    /** SE's Production layout: search and list | required and description | queue and output. */
    public static ProductionLayout threeZones() {
        int listWidth = 150;
        int listTop = 38 + 14;
        int rows = (PANES_BOTTOM - listTop) / ROW;
        int detailX = 6 + listWidth + 6;
        int detailWidth = 130;
        int rightX = detailX + detailWidth + 6;
        return new ProductionLayout(WIDE_WIDTH, 6, listTop, listWidth, rows, 6, detailX, 38, detailWidth, rightX, WIDE_WIDTH - 6 - rightX, 6,
                38, listWidth, detailX, 84, detailX + 86, detailWidth - 86, true);
    }

    /** The detail pane's bottom. */
    public int detailBottom() {
        return PANES_BOTTOM;
    }

    /** The list's bottom: its rows end here. */
    public int listBottom() {
        return listTop + rows * ROW;
    }

    /**
     * Whether Replicate pays a design's dust alone, keeping the parts it could have paid with: a held Shift or the Dust only switch, either
     * (the owner's answers of 2026-11-16 and 2026-12-02; the hint under a two-price design says both).
     */
    public static boolean paysDustAlone(boolean shiftHeld, boolean switchOn) {
        return shiftHeld || switchOn;
    }

    /** Room for a name in a row: the row less its icon and the margins. */
    public int nameWidth() {
        return listWidth - 24 - 4;
    }
}
