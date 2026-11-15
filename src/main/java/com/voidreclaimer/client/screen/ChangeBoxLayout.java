package com.voidreclaimer.client.screen;

/**
 * How the assembly view's change box (the stats a hovered part would change) is laid out: each value beside its label, or, where that
 * box would be wider than the view, under it, indented. A stacked box that would be taller than the view stays side by side, running
 * over the view's left edge as before. Pure, so a unit test sizes it.
 *
 * @param stacked whether each value goes under its label
 * @param width the box's width, padding included
 * @param height the box's height, the part's name and padding included
 */
record ChangeBoxLayout(boolean stacked, int width, int height) {
    /** One line of text. */
    static final int LINE = 10;
    /** Inside the box, from its left edge to the text. */
    static final int PAD = 3;
    /** From a label's right end to its value, side by side. */
    static final int GAP = 6;
    /** How far in a value under its label starts. */
    static final int INDENT = 6;

    /**
     * The layout for {@code rows} label and value pairs whose widest label and widest value are {@code labelWidth} and
     * {@code valueWidth}, under a part name {@code partWidth} wide, in a view with {@code roomWidth} by {@code roomHeight} to spare.
     */
    static ChangeBoxLayout of(int labelWidth, int valueWidth, int partWidth, int rows, int roomWidth, int roomHeight) {
        int nameWidth = partWidth + 2 * PAD;
        ChangeBoxLayout side = new ChangeBoxLayout(false, Math.max(labelWidth + GAP + valueWidth + 2 * PAD, nameWidth), height(rows + 1));
        if (side.width <= roomWidth) {
            return side;
        }
        ChangeBoxLayout stacked = new ChangeBoxLayout(true, Math.max(Math.max(labelWidth, INDENT + valueWidth) + 2 * PAD, nameWidth),
                height(2 * rows + 1));
        return stacked.height <= roomHeight ? stacked : side;
    }

    private static int height(int lines) {
        return lines * LINE + PAD + 1;
    }

    /** Where row {@code i}'s label is drawn, down from the box's top. */
    int labelY(int i) {
        return PAD + LINE + (stacked ? 2 * i : i) * LINE;
    }

    /** Where row {@code i}'s value is drawn, down from the box's top. */
    int valueY(int i) {
        return labelY(i) + (stacked ? LINE : 0);
    }

    /** Where every value is drawn, in from the box's left, beside labels {@code labelWidth} wide at most. */
    int valueX(int labelWidth) {
        return stacked ? PAD + INDENT : PAD + labelWidth + GAP;
    }
}
