package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.client.screen.ScreenOpacity;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A dim plate behind a group of the HUD's readings (the UI redo, row n1202k-ui-hud-opacity; docs/design/ui.md, "Redo (2026-12)"): the HUD's
 * dark ground, as solid as the client config's {@code hud.plateOpacityPercent} (50 by default), a little wider than what it holds, so a
 * reading stays legible over a bright sky or a sun. The text, bars and marks drawn on it stay solid. None at 0. The fill carries its alpha
 * in its own colour, so HUD batching mods draw it the same.
 */
public final class HudPlate {
    /** How far a plate reaches past what it holds on each side. */
    public static final int PAD = 2;

    private HudPlate() {}

    /** The plate's colour at {@code percent} solid: the HUD's ground. */
    public static int colour(int percent) {
        return ScreenOpacity.of(Kit.HUD_GROUND, percent);
    }

    /** Whether a plate is drawn at {@code percent}: not at 0, where the HUD draws its readings straight on the world as before. */
    public static boolean shows(int percent) {
        return percent > 0;
    }

    /** Draws a plate round x0 to x1 and y0 to y1, {@link #PAD} px wider each side. */
    public static void draw(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        int percent = ClientConfig.PLATE_OPACITY.get();
        if (shows(percent)) {
            graphics.fill(x0 - PAD, y0 - PAD, x1 + PAD, y1 + PAD, colour(percent));
        }
    }
}
