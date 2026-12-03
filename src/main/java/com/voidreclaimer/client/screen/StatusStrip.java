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

    /** Draws the strip across x0 to x1 at y. */
    public static void draw(GuiGraphics graphics, Font font, int x0, int y, int x1, State state, Component word, long stored, long capacity) {
        graphics.drawString(font, state.mark(), x0, y + 2, state.colour(), false);
        graphics.drawString(font, word, x0 + font.width(state.mark()) + 4, y + 2, state.colour(), false);
        double share = powerShare(stored, capacity);
        int barLeft = x1 - BAR;
        graphics.fill(barLeft, y + 4, x1, y + 8, Kit.OUTLINE);
        graphics.fill(barLeft, y + 4, barLeft + (int) Math.round(BAR * share), y + 8, powerColour(share));
        String percent = Math.round(share * 100) + "%";
        graphics.drawString(font, percent, barLeft - 3 - font.width(percent), y + 2, Kit.DIM, false);
    }
}
