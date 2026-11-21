package com.voidreclaimer.client.screen;

/**
 * How many of a text's lines a box with {@code room} lines shows, and whether the last one shown is cut: then it ends in an ellipsis and
 * the whole text is read in a tooltip over the lines (the Replicator's detail box; docs/design/ui.md: "Cut text ends in '…' and shows in full on hover"). Pure.
 */
public record CutLines(int shown, boolean cut) {
    public static CutLines of(int lines, int room) {
        int shown = Math.max(0, Math.min(lines, room));
        return new CutLines(shown, shown < lines);
    }

    /**
     * {@code text} cut to {@code room} pixels, as {@code width} measures a string: whole when it fits, else its longest start that fits with "..." after it
     * (the end of what is kept loses its spaces first). A room too small for the three dots gives "".
     */
    public static String fit(java.util.function.ToIntFunction<String> width, String text, int room) {
        if (width.applyAsInt(text) <= room) {
            return text;
        }
        for (int keep = text.length() - 1; keep >= 0; keep--) {
            String cut = text.substring(0, keep).stripTrailing() + "...";
            if (width.applyAsInt(cut) <= room) {
                return cut;
            }
        }
        return "";
    }
}
