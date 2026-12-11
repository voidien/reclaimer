package com.voidreclaimer.client.screen;

import com.voidreclaimer.mixin.GuiOverlayAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The action bar's line drawn again over a screen whose panel covers vanilla's (known issue control-tab-rename-refusal-hidden): the
 * Control tab's 320 by 236 panel reaches below the action bar's line at GUI scale 2, so a rename the server refused said why only faintly
 * through it. While the line shows, the screen draws it last, at vanilla's place, on a dark plate, fading as vanilla's does. Only for a
 * screen that does not pause the game, whose action bar line still counts down.
 */
public final class ActionBarEcho {
    /** How far above the screen's foot vanilla centres the action bar line ({@code Gui.renderOverlayMessage}): its text 4 px higher. */
    static final int FROM_FOOT = 68;
    /** The plate round the words. */
    static final int PAD = 3;
    private static final int PLATE = 0xD0000000;

    private ActionBarEcho() {}

    /** Vanilla's alpha for the line with {@code time} ticks left (partial ticks taken off): full until its last second, then fading. */
    static int alpha(float time) {
        return Math.max(0, Math.min(255, (int) (time * 255.0F / 20.0F)));
    }

    /** The top of the line's words on a screen {@code height} high, where vanilla draws them. */
    static int textTop(int height) {
        return height - FROM_FOOT - 4;
    }

    /** Draws the action bar's line, if it shows, over the screen {@code width} by {@code height}. */
    public static void draw(GuiGraphics graphics, Font font, int width, int height, float partialTick) {
        GuiOverlayAccessor bar = (GuiOverlayAccessor) Minecraft.getInstance().gui;
        Component message = bar.void_reclaimer$overlayMessage();
        if (message == null || bar.void_reclaimer$overlayTime() <= 0) {
            return;
        }
        int alpha = alpha(bar.void_reclaimer$overlayTime() - partialTick);
        // Text drawn with an alpha under 4 shows solid; vanilla draws nothing under 8, nor do we.
        if (alpha <= 8) {
            return;
        }
        FormattedCharSequence line = com.voidreclaimer.client.hud.HudPiece.cut(font, message, width - 2 * PAD - 4);
        int w = font.width(line);
        int x = (width - w) / 2;
        int y = textTop(height);
        graphics.pose().pushPose();
        // Over the screen's widgets and tooltips' layer, as the line is the newest thing the server said.
        graphics.pose().translate(0, 0, 400);
        int plateAlpha = (PLATE >>> 24) * alpha / 255;
        graphics.fill(x - PAD, y - PAD, x + w + PAD, y + font.lineHeight + PAD - 1, plateAlpha << 24);
        graphics.drawString(font, line, x, y, alpha << 24 | Kit.TEXT & 0xFFFFFF);
        graphics.pose().popPose();
    }
}
