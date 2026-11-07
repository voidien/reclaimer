package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;

/**
 * The HUD's blinking warnings and the link's static, made steady when the player asks for less flashing (client config
 * {@code hud.reduceFlashing}, docs/design/ui.md, "Config"): a warning then shows all the time, and the static keeps one pattern.
 */
public final class Flashing {
    private Flashing() {}

    /** Whether the player asked for less flashing. */
    public static boolean reduced() {
        return ClientConfig.REDUCE_FLASHING.get();
    }

    /** Whether a warning that blinks on and off every {@code half} ticks shows at {@code ticks}: always, when flashing is reduced. */
    public static boolean shown(boolean reduce, int ticks, int half) {
        return reduce || ticks / half % 2 == 0;
    }

    /** The seed for the static's dashes at {@code ticks}: new each tick, so they crawl, or one for all ticks when flashing is reduced. */
    public static long staticSeed(boolean reduce, int ticks, int step) {
        return reduce ? step : ticks * (long) step;
    }
}
