package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The screen's edge near a G-force limit (G-force, step 4c; docs/design/ui.md, "G-force meter"): a glow fading in from all four sides,
 * amber from 70% of a limit and red at it, in the meter's colour ({@link GForceHudLine#colour}), stronger the nearer the limit
 * ({@link GForceWarning#edge}). It pulses once a second, or holds steady and dimmer with less flashing ({@link Flashing}). Drawn over the
 * camera's overlays and under the rest of the HUD, in stepped 1 px frames, since {@link GuiGraphics#fillGradient} runs one way only.
 */
public final class GForceEdgeLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("g_force_edge");
    /** The glow's depth, a sixteenth of the screen's shorter side, kept between these, in GUI pixels. */
    static final int SHALLOWEST = 8;
    static final int DEEPEST = 32;
    /** The glow's alpha at the very edge, at full strength and the top of a pulse. */
    static final float MOST_ALPHA = 0.55f;
    /** One pulse, in ticks, and its low point, which is also where it holds with less flashing. */
    static final float PULSE_TICKS = 20f;
    static final float PULSE_LOW = 0.5f;

    private GForceEdgeLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        double share = GForceHudLine.share();
        double strength = GForceWarning.edge(share);
        if (strength <= 0.0) {
            return;
        }
        float pulse = pulse(Flashing.reduced(), mc.player.tickCount + delta.getGameTimeDeltaPartialTick(false));
        int rgb = GForceHudLine.colour(GForceWarning.level(share));
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int depth = depth(width, height);
        for (int inset = 0; inset < depth && inset * 2 < Math.min(width, height); inset++) {
            int alpha = alpha(strength, pulse, inset, depth);
            if (alpha <= 0) {
                break;
            }
            int colour = alpha << 24 | rgb;
            int right = width - inset;
            int bottom = height - inset;
            // A 1 px frame at this inset: top and bottom rows whole, the sides between them, so nothing is drawn twice.
            graphics.fill(inset, inset, right, inset + 1, colour);
            graphics.fill(inset, bottom - 1, right, bottom, colour);
            graphics.fill(inset, inset + 1, inset + 1, bottom - 1, colour);
            graphics.fill(right - 1, inset + 1, right, bottom - 1, colour);
        }
    }

    /** The glow's depth on a {@code width} by {@code height} GUI. */
    static int depth(int width, int height) {
        return Math.max(SHALLOWEST, Math.min(DEEPEST, Math.min(width, height) / 16));
    }

    /** The pulse's share at {@code ticks}, {@link #PULSE_LOW} to 1, or {@link #PULSE_LOW} always with less flashing. */
    static float pulse(boolean reduce, float ticks) {
        if (reduce) {
            return PULSE_LOW;
        }
        float wave = (float) (Math.cos(ticks * 2 * Math.PI / PULSE_TICKS) + 1) / 2f;
        return PULSE_LOW + (1f - PULSE_LOW) * wave;
    }

    /** The alpha, 0 to 255, of the frame {@code inset} pixels in: fading as the square of the way in, so it softens toward the middle. */
    static int alpha(double strength, float pulse, int inset, int depth) {
        double outward = 1.0 - (double) inset / depth;
        return (int) Math.round(255 * MOST_ALPHA * Math.max(0.0, Math.min(1.0, strength)) * pulse * outward * outward);
    }
}
