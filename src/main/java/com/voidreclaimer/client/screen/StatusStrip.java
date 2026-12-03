package com.voidreclaimer.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * A machine's status strip (the UI redo's machine standard, row n1202k-ui-machine-standard; docs/design/ui.md, "Redo (2026-12)"): on
 * the left a state's mark and word (✓ running, ▲ needs a look, ■ stopped: a shape as well as a colour), on the right its power as a bar
 * and a share. {@link #HEIGHT} px tall. Why it stopped is said under it, in the machine's own lines.
 */
public final class StatusStrip {
    /** A state's mark and colour: kept as values rather than an enum, so a machine of an addon can bring one. */
    public record State(String mark, int colour) {}

    public static final State RUNNING = new State("✓", Kit.OK);
    public static final State WARNING = new State("▲", Kit.CAUTION);
    public static final State STOPPED = new State("■", Kit.CRITICAL);
    /** Stopped by the player's choice, or not set up yet: nothing is wrong, so the mark and word are dim, not red (first on the Station Anchor). */
    public static final State OFF = new State("■", Kit.DIM);
    public static final int HEIGHT = 12;
    /** The power bar's width. */
    static final int BAR = 40;

    private StatusStrip() {}

    /** How full the power is, 0 to 1: none for a machine that holds none. */
    public static double powerShare(long stored, long capacity) {
        return capacity <= 0 ? 0 : Math.max(0, Math.min(1, stored / (double) capacity));
    }

    /** The power bar's colour: amber under a fifth, as a running machine is about to stop; else the AI's cyan. */
    public static int powerColour(double share) {
        return share < 0.2 ? Kit.CAUTION : Kit.CYAN;
    }

    /**
     * Draws the strip across x0 to x1 at y. In a narrow panel the word comes first: the percent beside the bar gives way when the word
     * needs its room (the bar alone then says how full, as a pane header's count does), and a word longer than the room is cut with "...".
     *
     * @return whether the word was cut, so the screen can show it whole under the mouse
     */
    public static boolean draw(GuiGraphics graphics, Font font, int x0, int y, int x1, State state, Component word, long stored, long capacity) {
        return draw(graphics, font, x0, y, x1, state, word, stored, capacity, powerColour(powerShare(stored, capacity)));
    }

    /**
     * As {@link #draw(GuiGraphics, Font, int, int, int, State, Component, long, long)}, with the bar in {@code barColour}: for a machine whose
     * own rule says when its store runs low (the Station Anchor warns at its config's share, not at a fifth).
     */
    public static boolean draw(GuiGraphics graphics, Font font, int x0, int y, int x1, State state, Component word, long stored, long capacity, int barColour) {
        graphics.drawString(font, state.mark(), x0, y + 2, state.colour(), false);
        int wordX = x0 + font.width(state.mark()) + 4;
        double share = powerShare(stored, capacity);
        int barLeft = x1 - BAR;
        graphics.fill(barLeft, y + 4, x1, y + 8, Kit.OUTLINE);
        graphics.fill(barLeft, y + 4, barLeft + (int) Math.round(BAR * share), y + 8, barColour);
        String percent = Math.round(share * 100) + "%";
        int percentLeft = barLeft - 3 - font.width(percent);
        int wordWidth = font.width(word);
        boolean showsPercent = showsPercent(wordX + wordWidth, percentLeft);
        if (showsPercent) {
            graphics.drawString(font, percent, percentLeft, y + 2, Kit.DIM, false);
        }
        int room = wordRoom(wordX, showsPercent ? percentLeft : barLeft);
        if (wordWidth <= room) {
            graphics.drawString(font, word, wordX, y + 2, state.colour(), false);
            return false;
        }
        String cut = font.plainSubstrByWidth(word.getString(), Math.max(0, room - font.width("..."))) + "...";
        graphics.drawString(font, cut, wordX, y + 2, state.colour(), false);
        return true;
    }

    /** Whether the percent fits between the word's end and the bar, with {@link #GAP} between. */
    static boolean showsPercent(int wordRight, int percentLeft) {
        return wordRight + GAP <= percentLeft;
    }

    /** The word's room: from its left to {@code before} (the percent, or the bar when the percent gave way), less {@link #GAP}. */
    static int wordRoom(int wordX, int before) {
        return before - GAP - wordX;
    }

    /** The least gap between the word and what is right of it. */
    static final int GAP = 4;
}
