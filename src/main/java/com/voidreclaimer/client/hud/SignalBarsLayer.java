package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.link.SignalMath;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The link's strength while the mind is in a shell: bars in the top right corner, the way a phone shows it, on the HUD's dim plate. A lit bar
 * is bright (cyan, or red when one bar or none is left), an unlit one dull as a toggle icon that is off ({@link ToggleIcons#DIM}; the UI
 * audit's "bright and dull icon look", 2026-12-11: they were bare bars, the unlit ones a faint white, straight on the world).
 */
public final class SignalBarsLayer {
    private static final int MARGIN = 6;
    private static final int BAR_WIDTH = 3;
    private static final int BAR_GAP = 1;
    private static final int BAR_STEP = 3;
    private static final int LIT = Kit.CYAN;
    private static final int WEAK = Kit.CRITICAL;
    static final int UNLIT = ToggleIcons.DIM;

    private SignalBarsLayer() {}

    /** How far the bars reach in from the screen's right edge, its plate included, in the corner's frame ({@link HudScale#topRight}); 0 while they don't show. */
    static int width(Minecraft minecraft) {
        return shown(minecraft) ? MARGIN + SignalMath.BARS * (BAR_WIDTH + BAR_GAP) + HudPlate.PAD : 0;
    }

    /** Where the bars and their plate end, in the corner's frame ({@link HudScale#topRight}); 0 while they don't show. The Swarm Uplink's lines go under them. */
    static int bottom(Minecraft minecraft) {
        return shown(minecraft) ? MARGIN + SignalMath.BARS * BAR_STEP + HudPlate.PAD : 0;
    }

    private static boolean shown(Minecraft minecraft) {
        // Negative with no link: the main body's dust storage is what says the mind is away.
        return minecraft.player != null && !minecraft.options.hideGui && minecraft.player.getData(ModAttachments.HOME_DUST_CAPACITY) >= 0f;
    }

    /** Bar {@code bar} (0 the shortest) of a signal with {@code lit} bars lit: bright where lit, red when one or none is lit, else dull. */
    static int colour(int bar, int lit) {
        if (bar >= lit) {
            return UNLIT;
        }
        return lit <= 1 ? WEAK : LIT;
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!shown(minecraft)) {
            return;
        }
        int lit = SignalMath.bars(minecraft.player.getData(ModAttachments.LINK_SIGNAL));
        int bottom = MARGIN + SignalMath.BARS * BAR_STEP;
        int left = graphics.guiWidth() - MARGIN - SignalMath.BARS * (BAR_WIDTH + BAR_GAP);
        // The last bar's gap is not drawn: the plate ends at the last bar.
        HudPlate.draw(graphics, left, MARGIN, left + SignalMath.BARS * (BAR_WIDTH + BAR_GAP) - BAR_GAP, bottom);
        for (int bar = 0; bar < SignalMath.BARS; bar++) {
            int x = left + bar * (BAR_WIDTH + BAR_GAP);
            graphics.fill(x, bottom - (bar + 1) * BAR_STEP, x + BAR_WIDTH, bottom, colour(bar, lit));
        }
        HudKeepOut.claim("signal_bars", graphics, left - HudPlate.PAD, 0, graphics.guiWidth(), bottom + HudPlate.PAD);
    }
}
