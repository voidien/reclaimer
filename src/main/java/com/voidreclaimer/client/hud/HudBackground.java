package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;

/**
 * How solid the HUD's backgrounds are (docs/design/ui.md, "Config"): the client config's {@code hud.backgroundOpacity} scales the alpha of
 * the bars' tracks and the boxes behind the HUD's pieces. A bar's fill, its outline, the text and the marks stay solid: they carry the
 * reading. A fill carries its alpha in the vertex colour, so HUD batching mods draw it the same.
 */
public final class HudBackground {
    private HudBackground() {}

    /** {@code argb}, a background's colour, at the config's opacity. */
    public static int of(int argb) {
        return fade(argb, ClientConfig.BACKGROUND_OPACITY.get());
    }

    /** {@code argb} with its alpha times {@code opacity} (0 to 1, outside that range clamped), its colour unchanged. */
    static int fade(int argb, double opacity) {
        double share = Math.max(0, Math.min(1, opacity));
        int alpha = (int) Math.round((argb >>> 24) * share);
        return alpha << 24 | argb & 0xFFFFFF;
    }
}
