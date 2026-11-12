package com.voidreclaimer.client.debug;

import java.util.ArrayList;
import java.util.List;

/**
 * An item's tooltip as numbered lines of plain text ({@code /vrphoto tooltip}), so a tooltip is checked by reading the chat or the
 * log, with no mouse over a slot and no screenshot. Pure text in, text out.
 */
public final class TooltipText {
    /** One tooltip line: what it says, and its colour's name ("yellow", "#55FFAA") or an empty string for the default. */
    public record Line(String text, String colour) {}

    private TooltipText() {}

    /** A heading with {@code item} and the count, then each line numbered, a blank one said as such, a coloured one with its colour. */
    public static List<String> lines(String item, List<Line> tooltip) {
        List<String> out = new ArrayList<>();
        out.add("Tooltip of " + item + ": " + tooltip.size() + (tooltip.size() == 1 ? " line" : " lines"));
        for (int i = 0; i < tooltip.size(); i++) {
            Line line = tooltip.get(i);
            String text = line.text().isEmpty() ? "(blank)" : line.text();
            out.add((i + 1) + ": " + text + (line.colour().isEmpty() ? "" : " [" + line.colour() + "]"));
        }
        return out;
    }
}
