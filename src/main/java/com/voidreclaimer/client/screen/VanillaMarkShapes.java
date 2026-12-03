package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.screen.VanillaKitLayout.Rect;
import java.util.ArrayList;
import java.util.List;

/**
 * The marks kit 3 draws on vanilla's container screens in place of vanilla's own ({@link KitMarks}; {@code docs/design/ui.md}, "Vanilla
 * screens in kit 3"): each mark a list of rectangles, in the image's own coordinates as a slot's x and y are, so the unit tests check where
 * they fall without the game. Designed fresh as plain rectangles, not traced from Mojang's pixels. Pure.
 */
public final class VanillaMarkShapes {
    /**
     * The crafting table's arrow, where vanilla's stands (between the grid and the result, 22 x 15 at 90, 35 of {@code CraftingScreen}'s
     * 176 x 166 image): inside JEI's "Show all recipes" area on that screen, so a hover over the mark still finds it.
     */
    public static final Rect CRAFTING_ARROW = new Rect(90, 35, 22, 15);
    /** A result well's side: the 24 px vanilla's recipe book tints for a ghost result, in a 1 px edge. */
    public static final int RESULT_WELL = 26;
    /** From a result well's top left to its slot's item: the edge and the 4 px the ghost tint reaches round the 16 px item. */
    public static final int RESULT_INSET = 5;
    /** A slot's item, and the dark middle of a kit 3 well ({@code kit/slot}: 16 px inside a clear 1 px margin). */
    public static final int ITEM = 16;

    private VanillaMarkShapes() {}

    /**
     * An arrow pointing right that fills a box of w x h at x, y: a shaft through the middle, a third of the height (odd, so it sits on the
     * box's middle row), and a head of (h + 1) / 2 columns, each 2 px shorter than the one before, so its sides run at 45 degrees.
     */
    public static List<Rect> arrowRight(int x, int y, int width, int height) {
        List<Rect> rects = new ArrayList<>();
        int head = (height + 1) / 2;
        int shaftWidth = width - head;
        int shaft = Math.max(1, (height / 3) | 1);
        if (shaftWidth > 0) {
            rects.add(new Rect(x, y + (height - shaft) / 2, shaftWidth, shaft));
        }
        for (int column = 0; column < head; column++) {
            int tall = height - 2 * column;
            if (tall <= 0) {
                break;
            }
            rects.add(new Rect(x + shaftWidth + column, y + column, 1, tall));
        }
        return rects;
    }

    /** {@link #arrowRight(int, int, int, int)} filling the box {@code at}. */
    public static List<Rect> arrowRight(Rect at) {
        return arrowRight(at.x(), at.y(), at.width(), at.height());
    }

    /** The result well round a result slot whose item stands at slotX, slotY: {@link #RESULT_WELL} square, {@link #RESULT_INSET} out. */
    public static Rect resultWell(int slotX, int slotY) {
        return new Rect(slotX - RESULT_INSET, slotY - RESULT_INSET, RESULT_WELL, RESULT_WELL);
    }

    /** A result well's inside: the well less its 1 px edge, the 24 px the recipe book's ghost result tints. */
    public static Rect inside(Rect well) {
        return new Rect(well.x() + 1, well.y() + 1, well.width() - 2, well.height() - 2);
    }

    /** A result well's 1 px edge, as four rectangles: top, bottom, left and right, the sides between the top and the bottom. */
    public static List<Rect> edge(Rect well) {
        int x = well.x();
        int y = well.y();
        int w = well.width();
        int h = well.height();
        return List.of(new Rect(x, y, w, 1), new Rect(x, y + h - 1, w, 1), new Rect(x, y + 1, 1, h - 2), new Rect(x + w - 1, y + 1, 1, h - 2));
    }

    /**
     * A result well's dark inside less the 16 px middle where its slot's own kit 3 well is already dark ({@link VanillaKit#draw}), as four
     * rectangles round it: so the two meet edge to edge into one even well, with no darker square in the middle where they would overlap.
     */
    public static List<Rect> ring(Rect well) {
        Rect in = inside(well);
        int itemX = well.x() + RESULT_INSET;
        int itemY = well.y() + RESULT_INSET;
        int band = RESULT_INSET - 1;
        return List.of(new Rect(in.x(), in.y(), in.width(), band),
                new Rect(in.x(), itemY + ITEM, in.width(), in.y() + in.height() - itemY - ITEM),
                new Rect(in.x(), itemY, band, ITEM),
                new Rect(itemX + ITEM, itemY, in.x() + in.width() - itemX - ITEM, ITEM));
    }

    /** Whether two rectangles share a pixel. */
    public static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.x() + b.width() && b.x() < a.x() + a.width() && a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
    }

    /** Whether {@code inner} lies wholly within {@code outer}. */
    public static boolean within(Rect inner, Rect outer) {
        return inner.x() >= outer.x() && inner.y() >= outer.y() && inner.x() + inner.width() <= outer.x() + outer.width()
                && inner.y() + inner.height() <= outer.y() + outer.height();
    }

    /**
     * Whether a mark may be drawn at {@code mark}: no well overlaps it. A mod's menu on a vanilla screen class may put slots where vanilla's
     * mark stands, and the mark then gives way rather than draw over a slot.
     */
    public static boolean clear(Rect mark, List<Rect> wells) {
        for (Rect well : wells) {
            if (overlaps(mark, well)) {
                return false;
            }
        }
        return true;
    }
}
