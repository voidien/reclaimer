package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;

/**
 * The HUD's blinking warnings, the link's static and a body's Running Lights, made steady when the player asks for less flashing (client config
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

    /** A pattern whose steps are shorter than this many seconds counts as fast (the owner's answer, 2026-11-12). */
    public static final float FAST_STEP_SECONDS = 0.25f;

    /**
     * How bright Running Lights of {@code pattern} are {@code seconds} into its loop: a fast pattern (steps under
     * {@link #FAST_STEP_SECONDS}) is held at its brightest step when flashing is reduced; a slow one blinks as ever (i159, 2026-11-12).
     */
    public static float light(boolean reduce, com.voidreclaimer.api.body.LightPattern pattern, double seconds) {
        return reduce && pattern.stepSeconds() < FAST_STEP_SECONDS ? pattern.brightest() : pattern.brightness(seconds);
    }

    /** The seed for the static's dashes at {@code ticks}: new each tick, so they crawl, or one for all ticks when flashing is reduced. */
    public static long staticSeed(boolean reduce, int ticks, int step) {
        return reduce ? step : ticks * (long) step;
    }
}
