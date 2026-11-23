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

    /** How many lines each of two texts in one box takes ({@link #share}). */
    public record Share(int first, int second) {}

    /**
     * How the Replicator's detail box shares {@code room} lines between the line saying what a block is (first, {@code firstLines} long once
     * wrapped) and the recipe's description (second): the first takes what it needs of the room, and the second what is left, but only when
     * that is two lines or more, since one cut line of it beside the first says the same words twice (the design's row has the whole
     * description in its tooltip). With less than two lines of room, as when a reason or a price note has taken the rest, the second keeps
     * them: the box as it was before the first existed. Pure.
     */
    public static Share share(int room, int firstLines, int secondLines) {
        if (secondLines > 0 && room < 2) {
            return new Share(0, Math.max(0, Math.min(secondLines, room)));
        }
        int first = Math.max(0, Math.min(firstLines, room));
        int second = Math.max(0, Math.min(secondLines, room - first));
        return first > 0 && second < 2 ? new Share(first, 0) : new Share(first, second);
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
