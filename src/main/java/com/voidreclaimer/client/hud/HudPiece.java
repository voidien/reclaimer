package com.voidreclaimer.client.hud;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/**
 * One thing in a HUD slot this frame (docs/design/ui.md, "HUD slots"): how wide and tall it is, and how to draw it at (x, y) in
 * {@code room} px of width. The slot places it ({@link HudSlots}); the piece only draws, and is cut to the room when wider
 * (or, from {@link #fitted}, shown in a shorter form or wrapped).
 */
public record HudPiece(int width, int height, Drawer drawer) {
    /** A line of text and the space under it. */
    public static final int ROW = 10;
    /** The most rows a line wraps onto when even its shortest form is wider than its slot ({@link #fitted}). */
    public static final int MAX_ROWS = 3;
    /** The most rows a centred line wraps onto at the top centre ({@link #centredIn}; the owner's answer of 2026-11-11: two, not three). */
    public static final int MAX_CENTRED_ROWS = 2;
    private static final String CUT = "...";

    /** Draws a piece at its place: {@code x} is the slot's left edge and {@code room} its width. */
    @FunctionalInterface
    public interface Drawer {
        void draw(GuiGraphics graphics, int x, int y, int room);
    }

    /** A line of text from the slot's left edge, with a shadow, cut where it runs out of room. */
    public static HudPiece line(Component text, int colour) {
        Font font = Minecraft.getInstance().font;
        return new HudPiece(font.width(text), ROW, (graphics, x, y, room) -> graphics.drawString(font, cut(font, text, room), x, y, colour));
    }

    /** A line of text centred in the slot, with a shadow, cut where it runs out of room. */
    public static HudPiece centred(Component text, int colour) {
        Font font = Minecraft.getInstance().font;
        return new HudPiece(font.width(text), ROW, (graphics, x, y, room) -> graphics.drawCenteredString(font, cut(font, text, room), x + room / 2, y, colour));
    }

    /**
     * A line of text centred in the slot; wider than {@code room}, it wraps onto as many rows as it needs, each centred, up to
     * {@link #MAX_CENTRED_ROWS}, rather than being cut; past that it is cut.
     */
    public static HudPiece centredIn(int room, Component text, int colour) {
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> rows = font.width(text) <= room ? List.of() : font.split(text, Math.max(1, room));
        if (!wraps(rows.size(), MAX_CENTRED_ROWS)) {
            return centred(text, colour);
        }
        int width = rows.stream().mapToInt(font::width).max().orElse(0);
        return new HudPiece(width, ROW * rows.size(), (graphics, x, y, slotRoom) -> {
            for (int i = 0; i < rows.size(); i++) {
                graphics.drawCenteredString(font, rows.get(i), x + slotRoom / 2, y + i * ROW, colour);
            }
        });
    }

    /** A line of text against the slot's right edge, with a shadow, cut where it runs out of room. */
    public static HudPiece right(Component text, int colour) {
        Font font = Minecraft.getInstance().font;
        return new HudPiece(font.width(text), ROW, (graphics, x, y, room) -> {
            FormattedCharSequence shown = cut(font, text, room);
            graphics.drawString(font, shown, x + room - font.width(shown), y, colour);
        });
    }

    /**
     * A line in its first form that fits in {@code room}, the forms given longest first, against the slot's right edge or from its left
     * (docs/design/ui.md, "HUD slots"). When none fits, the last wraps onto as many rows as it needs, up to {@link #MAX_ROWS}, rather than
     * being cut; past that it is cut.
     */
    public static HudPiece fitted(int room, int colour, boolean right, Component... forms) {
        Font font = Minecraft.getInstance().font;
        int[] widths = new int[forms.length];
        for (int i = 0; i < forms.length; i++) {
            widths[i] = font.width(forms[i]);
        }
        Component form = forms[firstFitting(room, widths)];
        List<FormattedCharSequence> rows = font.width(form) <= room ? List.of() : font.split(form, Math.max(1, room));
        if (!wraps(rows.size(), MAX_ROWS)) {
            return right ? right(form, colour) : line(form, colour);
        }
        int width = rows.stream().mapToInt(font::width).max().orElse(0);
        return new HudPiece(width, ROW * rows.size(), (graphics, x, y, slotRoom) -> {
            for (int i = 0; i < rows.size(); i++) {
                FormattedCharSequence row = rows.get(i);
                graphics.drawString(font, row, right ? x + slotRoom - font.width(row) : x, y + i * ROW, colour);
            }
        });
    }

    /** Whether a line that splits into {@code rows} rows is drawn wrapped: it needs a second row and no more than {@code most}; otherwise it is cut. */
    static boolean wraps(int rows, int most) {
        return rows >= 2 && rows <= most;
    }

    /** Which of a line's forms, {@code widths} wide and longest first, shows in {@code room}: the first that fits, or the last. */
    static int firstFitting(int room, int... widths) {
        for (int i = 0; i < widths.length; i++) {
            if (widths[i] <= room) {
                return i;
            }
        }
        return widths.length - 1;
    }

    /** {@code text} as drawn in {@code room} px: whole when it fits, otherwise cut and ended with "...", keeping its style. */
    public static FormattedCharSequence cut(Font font, Component text, int room) {
        if (font.width(text) <= room) {
            return text.getVisualOrderText();
        }
        FormattedText kept = font.substrByWidth(text, Math.max(0, room - font.width(CUT)));
        return Language.getInstance().getVisualOrder(FormattedText.composite(kept, FormattedText.of(CUT, text.getStyle())));
    }
}
