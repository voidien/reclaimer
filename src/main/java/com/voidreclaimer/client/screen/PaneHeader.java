package com.voidreclaimer.client.screen;

import java.util.Locale;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * A pane's header (the UI redo's shared widgets, docs/design/ui.md, "Redo (2026-12)", step 5): its name in dim capitals on the left, how
 * full it is ("3/5") on the right, and a 2 px bar under them, cyan, amber from four fifths full and red when full, as SE's inventory panes
 * show their volume. {@link #HEIGHT} px tall; what the pane holds starts under it.
 */
public final class PaneHeader {
    /** The name's line (9 px), a 1 px gap and the 2 px bar. */
    public static final int HEIGHT = 12;
    /** From this share full, the bar and count turn amber: near full, worth a look. */
    static final double NEAR_FULL = 0.8;

    private PaneHeader() {}

    /** The bar's colour for {@code used} of {@code capacity}: red when full (or past it), amber from {@link #NEAR_FULL}, else cyan. */
    public static int colour(int used, int capacity) {
        if (capacity <= 0 || used >= capacity) {
            return Kit.CRITICAL;
        }
        return used >= capacity * NEAR_FULL ? Kit.CAUTION : Kit.CYAN;
    }

    /** How much of a bar {@code width} px wide is filled for {@code used} of {@code capacity}: all of it when full or past. */
    public static int filled(int used, int capacity, int width) {
        if (capacity <= 0) {
            return width;
        }
        return (int) Math.round(width * Math.max(0, Math.min(used, capacity)) / (double) capacity);
    }

    /** A header with no count: {@code title} in dim capitals over a 1 px andesite rule, {@link #HEIGHT} px tall as the others. */
    public static void title(GuiGraphics graphics, Font font, int x0, int y, int x1, Component title) {
        graphics.drawString(font, title.getString().toUpperCase(Locale.ROOT), x0, y, Kit.DIM, false);
        graphics.fill(x0, y + 10, x1, y + 11, Kit.ANDESITE);
    }

    /** Whether the count fits right of the name with a gap; in a pane too narrow for both, the bar alone says how full it is. */
    static boolean showsCount(int nameWidth, int countWidth, int width) {
        return nameWidth + GAP + countWidth <= width;
    }

    /** The least room between the name and the count. */
    static final int GAP = 4;

    /** Draws the header across x0 to x1 at y: {@code title} in dim capitals, {@code used}/{@code capacity}, and the bar. */
    public static void draw(GuiGraphics graphics, Font font, int x0, int y, int x1, Component title, int used, int capacity) {
        draw(graphics, font, x0, y, x1, title, Kit.DIM, used, capacity);
    }

    /**
     * As {@link #draw(GuiGraphics, Font, int, int, int, Component, int, int)}, the name in {@code nameColour} (the Replicator's queue says
     * "PAUSED: LOW POWER" in red there) and cut with "..." to the header's width when it is wider ({@link #name}). Returns whether it was
     * cut, so the screen can show it whole under the mouse.
     */
    public static boolean draw(GuiGraphics graphics, Font font, int x0, int y, int x1, Component title, int nameColour, int used, int capacity) {
        String whole = title.getString().toUpperCase(Locale.ROOT);
        String name = name(font::width, whole, x1 - x0);
        graphics.drawString(font, name, x0, y, nameColour, false);
        String count = used + "/" + capacity;
        int colour = colour(used, capacity);
        if (showsCount(font.width(name), font.width(count), x1 - x0)) {
            graphics.drawString(font, count, x1 - font.width(count), y, colour == Kit.CYAN ? Kit.TEXT : colour, false);
        }
        graphics.fill(x0, y + 10, x1, y + 12, Kit.OUTLINE);
        graphics.fill(x0, y + 10, x0 + filled(used, capacity, x1 - x0), y + 12, colour);
        return !name.equals(whole);
    }

    /** The name as the header shows it in {@code width} px, as {@code measure} reads a string: whole, or cut with "..." ({@link CutLines#fit}). */
    static String name(ToIntFunction<String> measure, String upper, int width) {
        return CutLines.fit(measure, upper, width);
    }
}
