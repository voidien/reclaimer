package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.screen.VanillaKitLayout.Rect;
import com.voidreclaimer.client.screen.VanillaKitLayout.SlotSpot;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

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
    /**
     * The crafter's redstone mark, where vanilla's stands (16 x 16 at 97, 35 of {@code CrafterScreen}'s 176 x 166 image: vanilla draws it at
     * the screen's middle plus 9, less 48, which is that spot for its image), between the grid and the result well.
     */
    public static final Rect CRAFTER_SIGNAL = new Rect(97, 35, 16, 16);
    /** The signal pip's side, a square with its corners cut, centred in {@link #CRAFTER_SIGNAL}'s 16 px. */
    public static final int PIP = 10;
    /** How far a disabled slot's cross stands in from its 16 px item on every side: a 10 px cross, clear of the well's edge. */
    public static final int CROSS_INSET = 3;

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

    /**
     * A disabled slot's cross (the crafter's, row n1203i-da-vkit-crafter-marks), its item's top left at slotX, slotY: two 1 px diagonals
     * corner to corner of the {@link #ITEM} square less {@link #CROSS_INSET} on each side, one pixel each, with no pixel shared (the cross's
     * side is even, so its two lines pass between each other's pixels rather than meeting on one), so a fill with alpha is even all over.
     */
    public static List<Rect> slotOff(int slotX, int slotY) {
        List<Rect> rects = new ArrayList<>();
        int side = ITEM - 2 * CROSS_INSET;
        int left = slotX + CROSS_INSET;
        int top = slotY + CROSS_INSET;
        for (int step = 0; step < side; step++) {
            rects.add(new Rect(left + step, top + step, 1, 1));
            rects.add(new Rect(left + side - 1 - step, top + step, 1, 1));
        }
        return rects;
    }

    /**
     * The crafter's signal pip, solid, in the 16 px box at x, y ({@link #CRAFTER_SIGNAL}): a {@link #PIP} px square centred in it with its
     * four corner pixels cut, as three rectangles that share no pixel (the top row, the middle, the bottom row).
     */
    public static List<Rect> signalPip(int x, int y) {
        int left = x + (16 - PIP) / 2;
        int top = y + (16 - PIP) / 2;
        return List.of(new Rect(left + 1, top, PIP - 2, 1), new Rect(left, top + 1, PIP, PIP - 2), new Rect(left + 1, top + PIP - 1, PIP - 2, 1));
    }

    /**
     * The pip's outline, for the crafter unpowered: the edge of {@link #signalPip}'s shape, 1 px, as four rectangles that share no pixel
     * (the top and bottom rows, then the sides between them), its cut corners left open.
     */
    public static List<Rect> signalRing(int x, int y) {
        int left = x + (16 - PIP) / 2;
        int top = y + (16 - PIP) / 2;
        return List.of(new Rect(left + 1, top, PIP - 2, 1), new Rect(left + 1, top + PIP - 1, PIP - 2, 1), new Rect(left, top + 1, 1, PIP - 2),
                new Rect(left + PIP - 1, top + 1, 1, PIP - 2));
    }

    /**
     * The slots as the wells read them, with every slot {@code off} says is switched off (the crafter's disabled slots, by menu index)
     * marked as not shown, so it gets no well and is bare panel under its cross. The list keeps its order and size.
     */
    public static List<SlotSpot> switchedOff(List<SlotSpot> slots, IntPredicate off) {
        List<SlotSpot> out = new ArrayList<>(slots.size());
        for (int index = 0; index < slots.size(); index++) {
            SlotSpot slot = slots.get(index);
            out.add(off.test(index) ? new SlotSpot(slot.x(), slot.y(), false, slot.inPlayerInventory(), slot.locked(), slot.hasItem()) : slot);
        }
        return out;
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
