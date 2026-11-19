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
}
