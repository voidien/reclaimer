package com.voidreclaimer.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/**
 * One thing in a HUD slot this frame (docs/design/ui.md, "HUD slots"): how wide and tall it is, and how to draw it at (x, y) in
 * {@code room} px of width. The slot places it ({@link HudSlots}); the piece only draws, and is cut to the room when wider.
 */
public record HudPiece(int width, int height, Drawer drawer) {
    /** A line of text and the space under it. */
    public static final int ROW = 10;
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

    /** A line of text against the slot's right edge, with a shadow, cut where it runs out of room. */
    public static HudPiece right(Component text, int colour) {
        Font font = Minecraft.getInstance().font;
        return new HudPiece(font.width(text), ROW, (graphics, x, y, room) -> {
            FormattedCharSequence shown = cut(font, text, room);
            graphics.drawString(font, shown, x + room - font.width(shown), y, colour);
        });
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
