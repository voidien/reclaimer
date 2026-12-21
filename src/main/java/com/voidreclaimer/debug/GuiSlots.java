package com.voidreclaimer.debug;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The slot and hit-area part of the GUI layout list ({@code quick.sh gui}, F6 on a screen), pure: a container screen's slots grouped by
 * what they belong to, one line each with where to click and what each holds, and the screen's click spots that are no widget of their
 * own, such as the Fabricator's recipe-row stars (gui-slots-stars, 2026-12-20: a playthrough clicked those by guessed pixels).
 */
public final class GuiSlots {
    /**
     * One slot as the screen shows it: {@code index} in the menu, {@code containerIndex} in its own container, {@code group} what it
     * belongs to ("player inventory", "output"), its top-left in GUI pixels and its size, and its stack's item id ("" when empty).
     */
    public record Slot(int index, int containerIndex, String group, int x, int y, int size, String item, int count) {
        public boolean empty() {
            return item.isEmpty() || count <= 0;
        }
    }

    private GuiSlots() {}

    /** What a slot holds, for its line: {@code id xN}, or {@code empty}. */
    public static String contents(String item, int count) {
        return item.isEmpty() || count <= 0 ? "empty" : item + " x" + count;
    }

    /** A recipe row's star's name: whether the recipe is saved as a pattern (on) or not, and the row's name. */
    public static String star(boolean saved, String row) {
        return "star " + (saved ? "on" : "off") + ": " + row;
    }

    /**
     * The slots' lines: a heading with how many are shown, filled and hidden, then each group in the order its first slot comes, with
     * its count, and under it one line a slot: menu index, container index, top-left, centre (where to click), size and contents.
     * {@code hidden}: slots the screen has turned off, which are not listed. Nothing at all for a screen with no slots.
     */
    public static List<String> lines(List<Slot> slots, int hidden) {
        List<String> lines = new ArrayList<>();
        if (slots.isEmpty() && hidden == 0) {
            return lines;
        }
        Map<String, List<Slot>> groups = new LinkedHashMap<>();
        slots.forEach(slot -> groups.computeIfAbsent(slot.group(), g -> new ArrayList<>()).add(slot));
        long filled = slots.stream().filter(slot -> !slot.empty()).count();
        lines.add("Slots: " + slots.size() + " shown, " + filled + " filled" + (hidden > 0 ? ", " + hidden + " hidden" : "")
                + " (#menu [container]  x y  centre to click  size  contents)");
        groups.forEach((group, members) -> {
            long full = members.stream().filter(slot -> !slot.empty()).count();
            lines.add("  " + group + ": " + members.size() + " slots, " + full + " filled");
            for (Slot slot : members) {
                lines.add(String.format(Locale.ROOT, "    #%-3d [%2d]  %4d %4d  centre %4d %4d  %dx%d  %s", slot.index(), slot.containerIndex(),
                        slot.x(), slot.y(), slot.x() + slot.size() / 2, slot.y() + slot.size() / 2, slot.size(), slot.size(),
                        contents(slot.item(), slot.count())));
            }
        });
        return lines;
    }

    /**
     * The hit areas' lines: click spots inside a widget or drawn by the screen alone, each with its top-left, size and centre. They are
     * not checked for overlaps, as a star sits inside its row by design. Nothing for none.
     */
    public static List<String> spotLines(List<GuiLayout.Rect> spots) {
        List<String> lines = new ArrayList<>();
        if (spots.isEmpty()) {
            return lines;
        }
        lines.add("Hit areas: " + spots.size() + " (x y  size  centre to click  name)");
        for (GuiLayout.Rect spot : spots) {
            lines.add(String.format(Locale.ROOT, "  %4d %4d  %3d x %3d  centre %4d %4d  %s", spot.x(), spot.y(), spot.width(), spot.height(),
                    spot.x() + spot.width() / 2, spot.y() + spot.height() / 2, spot.name()));
        }
        return lines;
    }
}
