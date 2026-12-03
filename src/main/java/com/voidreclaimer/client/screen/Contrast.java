package com.voidreclaimer.client.screen;

/**
 * How well one colour reads on another (WCAG's contrast ratio), and a colour from data lifted until it reads: the one palette of the UI
 * redo (docs/design/ui.md, "Redo (2026-12)"). Plain arithmetic on 0xAARRGGBB ints, no game classes, so unit tests use it as it is.
 */
public final class Contrast {
    /** WCAG's floor for body text. */
    public static final double READABLE = 4.5;
    /** Steps of the lift toward {@link Kit#TEXT}: fine enough that a lifted colour keeps as much of its own hue as it can. */
    private static final int STEPS = 32;

    private Contrast() {}

    /** The contrast ratio of two colours, 1 (the same) to 21 (black on white); alpha is ignored. */
    public static double ratio(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /**
     * {@code colour} as it is when it reads at {@link #READABLE} or better on {@code ground}, else mixed toward {@link Kit#TEXT} in small
     * steps until it does. Its alpha is kept. A datapack's colour (a space weather's line, say) is drawn through this, so a dark one
     * still reads on the HUD's dark ground.
     */
    public static int readable(int colour, int ground) {
        if (ratio(colour, ground) >= READABLE) {
            return colour;
        }
        int alpha = colour & 0xFF000000;
        for (int step = 1; step <= STEPS; step++) {
            int mixed = alpha | mix(colour, Kit.TEXT, step / (double) STEPS);
            if (ratio(mixed, ground) >= READABLE) {
                return mixed;
            }
        }
        return alpha | Kit.TEXT & 0xFFFFFF;
    }

    /** {@code top} (ARGB, with its alpha) drawn over the solid colour {@code below}: the solid colour the eye sees. */
    public static int over(int top, int below) {
        double alpha = (top >>> 24) / 255.0;
        return 0xFF000000 | mix(below, top, alpha);
    }

    /** The RGB part of {@code from} moved {@code t} (0 to 1) of the way to {@code to}. */
    private static int mix(int from, int to, double t) {
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = from >> shift & 0xFF;
            int b = to >> shift & 0xFF;
            rgb |= (int) Math.round(a + (b - a) * t) << shift;
        }
        return rgb;
    }

    private static double luminance(int rgb) {
        return 0.2126 * channel(rgb >> 16) + 0.7152 * channel(rgb >> 8) + 0.0722 * channel(rgb);
    }

    private static double channel(int value) {
        double c = (value & 0xFF) / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
