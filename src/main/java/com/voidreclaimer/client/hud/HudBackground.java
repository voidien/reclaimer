package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;

/**
 * How solid the HUD's plates and boxes are (docs/design/ui.md, "Config"; the UI redo, row n1202k-ui-hud-opacity): the client config's {@code hud.plateOpacityPercent} (a whole number, so the config screen gives it a slider; a new key in the redo, as the old {@code backgroundOpacityPercent} of 100, every install's, would have drawn solid plates), 50 by default, scales the alpha of
 * the plates behind the HUD's stacks ({@link HudPlate}) and the boxes behind the signal map, the planetary grid and the boot's lines. A bar, its
 * empty track included, its outline, the text and the marks stay solid: they carry the reading. A fill carries its alpha in the vertex colour, so HUD batching mods draw it the same.
 */
public final class HudBackground {
    private HudBackground() {}

    /** {@code argb}, a background's colour, at the config's opacity. */
    public static int of(int argb) {
        return fade(argb, ClientConfig.PLATE_OPACITY.get() / 100.0);
    }

    /** {@code argb} with its alpha times {@code opacity} (0 to 1, outside that range clamped), its colour unchanged. */
    static int fade(int argb, double opacity) {
        double share = Math.max(0, Math.min(1, opacity));
        int alpha = (int) Math.round((argb >>> 24) * share);
        return alpha << 24 | argb & 0xFFFFFF;
    }
}
