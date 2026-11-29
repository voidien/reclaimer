package com.voidreclaimer.client.render;

import java.util.Locale;

/**
 * The lines of {@code /vrclient blackholes} (black holes Phase 4, a read-only debug aid): for each black hole the server last told of,
 * where it is, how far, whether {@link BlackHoleFar} draws it at its true place or nearer, how big its shadow is on screen and how bright
 * it is drawn, by the camera and screen of the last frame, so a client check is a read and not a guess from pixels. Pure, so it is
 * unit-tested.
 */
public final class BlackHoleReadout {
    private BlackHoleReadout() {}

    /** The first line: how many the last list holds, or that none is drawn outside deep space. */
    public static String heading(int count, boolean deepSpace) {
        String held = count == 0 ? "No black hole in sight" : count == 1 ? "1 black hole in sight" : count + " black holes in sight";
        return deepSpace ? held : held + ", and none is drawn outside deep space";
    }

    /**
     * One black hole's line. {@code distance} is from the last frame's camera; {@code farthest} is how far out a black hole is drawn at
     * most ({@link BlackHoleFar}: a share of the render distance) and {@code pixelShare} one pixel's height as a share of the distance,
     * both from the last frame, and 0 when no frame has been drawn in deep space yet.
     */
    public static String line(int number, double x, double y, double z, double edge, double sight, double distance, double farthest,
                              double pixelShare) {
        StringBuilder out = new StringBuilder();
        out.append(number).append(". ").append(whole(x)).append(", ").append(whole(y)).append(", ").append(whole(z))
                .append(": edge ").append(tenths(edge)).append(" b, ").append(whole(distance)).append(" b away, sight ")
                .append(whole(sight));
        double fade = FarSize.fade(distance, sight, BlackHoleFar.FADES_OVER);
        if (distance < 1e-3) {
            return out.append(", at the camera: not drawn").toString();
        }
        if (fade <= 0) {
            return out.append(", past its sight: not drawn").toString();
        }
        if (pixelShare <= 0 || farthest <= 0) {
            return out.append(", not drawn yet").toString();
        }
        if (distance <= farthest) {
            out.append(", at its true place");
        } else {
            out.append(", drawn nearer at ").append(whole(farthest)).append(" b (x").append(scale(farthest / distance)).append(')');
        }
        double outer = edge * BlackHoleFar.GLOW_OUTER;
        double drawn = FarSize.share(outer, distance, pixelShare, BlackHoleFar.MIN_PIXELS) / BlackHoleFar.GLOW_OUTER / pixelShare;
        double real = edge / distance / pixelShare;
        out.append(", shadow ").append(tenths(drawn)).append(" px round");
        if (drawn > real * 1.0001) {
            out.append(" (held at the floor, true ").append(hundredths(real)).append(" px)");
        }
        if (fade < 1) {
            out.append(", fading in ").append(hundredths(fade));
        }
        double bright = fade * FarSize.dimming(outer, distance, pixelShare, BlackHoleFar.MIN_PIXELS, BlackHoleFar.DIMMEST);
        if (bright < fade) {
            out.append(", brightness ").append(hundredths(bright));
        }
        return out.toString();
    }

    private static String whole(double value) {
        return Long.toString(Math.round(value));
    }

    private static String tenths(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String hundredths(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String scale(double value) {
        return String.format(Locale.ROOT, "%.2g", value);
    }
}
