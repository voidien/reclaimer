package com.voidreclaimer.client.hud;

import com.voidreclaimer.earth.Sectors;
import java.util.List;

/** Where the Planetary Grid's map sits on the screen, pure: at the right edge, centred, north at the top. */
public final class PlanetaryGridLayout {
    public static final int CELL = 18;
    public static final int GAP = 1;
    /** The map's width and height. */
    public static final int SIZE = Sectors.GRID * CELL + (Sectors.GRID - 1) * GAP;
    public static final int MARGIN = 8;

    // A cell's glyphs, as rectangles {left, top, right, bottom} relative to the cell, right and bottom exclusive. They never
    // overlap, so all three show at once, and stay 2 px inside the cell, clear of the 1 px outline of the player's sector.
    /** A sector in progress: a cyan plus, 10 px across with arms 2 px thick, in the middle (UI 6.4a). */
    public static final List<int[]> PLUS = List.of(new int[] {4, 8, 14, 10}, new int[] {8, 4, 10, 8}, new int[] {8, 10, 10, 14});
    /** A raised Data Monolith: a pillar 2 px wide and 4 tall at the lower left (UI 6.4b). */
    public static final List<int[]> MONOLITH = List.of(new int[] {2, 12, 4, 16});
    /** A Spire tower: a needle 1 px wide under a cap 3 px wide, 5 tall in all, at the lower right (UI 6.4b). */
    public static final List<int[]> TOWER = List.of(new int[] {13, 11, 16, 12}, new int[] {14, 12, 15, 16});

    /** The legend's lines under the map's counts in the full HUD (the UI audit's Planetary Grid: "a 3-line legend in full mode"). */
    public static final int LEGEND_LINES = 3;
    /** The tallest a glyph stands in the legend's line; a taller one (the plus) is drawn smaller to fit. */
    public static final int LEGEND_GLYPH = 7;

    private PlanetaryGridLayout() {}

    /**
     * Whether the legend shows: in the full HUD only, and only when its lines, from {@code textBottom} down at {@code lineHeight} each, end
     * {@link #MARGIN} above the screen's bottom.
     */
    public static boolean legendShown(boolean fullHud, int textBottom, int lineHeight, int screenHeight) {
        return fullHud && textBottom + LEGEND_LINES * lineHeight <= screenHeight - MARGIN;
    }

    /** A glyph's bounding box {left, top, right, bottom} in its cell, from its rectangles: where the legend crops it from. */
    public static int[] bounds(List<int[]> rects) {
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int[] r : rects) {
            box[0] = Math.min(box[0], r[0]);
            box[1] = Math.min(box[1], r[1]);
            box[2] = Math.max(box[2], r[2]);
            box[3] = Math.max(box[3], r[3]);
        }
        return box;
    }

    /** The scale a glyph is drawn at in the legend: whole when it stands {@link #LEGEND_GLYPH} or less, else smaller to fit. */
    public static float legendScale(List<int[]> rects) {
        int[] box = bounds(rects);
        int tallest = Math.max(box[2] - box[0], box[3] - box[1]);
        return tallest <= LEGEND_GLYPH ? 1f : LEGEND_GLYPH / (float) tallest;
    }

    public static int left(int screenWidth) {
        return screenWidth - SIZE - MARGIN;
    }

    public static int top(int screenHeight) {
        return (screenHeight - SIZE) / 2;
    }

    /** The left edge of a sector's cell. */
    public static int cellX(int sector, int screenWidth) {
        return left(screenWidth) + Sectors.column(sector) * (CELL + GAP);
    }

    /** The top edge of a sector's cell. */
    public static int cellY(int sector, int screenHeight) {
        return top(screenHeight) + Sectors.row(sector) * (CELL + GAP);
    }
}
