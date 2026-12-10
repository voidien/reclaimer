package com.voidreclaimer.client.render;

import com.voidreclaimer.blackhole.BlackHoleDisk;
import java.util.Locale;

/**
 * The lines of {@code /vrclient blackholes} (black holes Phase 4, a read-only debug aid): for each black hole the server last told of,
 * where it is, how far, whether {@link BlackHoleFar} draws it at its true depth or pulled in past the chunks, how big its shadow is on screen,
 * how bright it is drawn and which way its disk lies, by the camera and screen of the last frame, so a client check is a read and not a guess from pixels. Pure, so it is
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
     * One black hole's line. {@code distance} is from the last frame's camera; {@code far} is that frame's far plane, past half of which
     * a point is pulled in ({@link FarSize#depth}), and {@code pixelShare} one pixel's height as a share of the distance, both 0 when no
     * frame has been drawn in deep space yet.
     */
    public static String line(int number, double x, double y, double z, double edge, double sight, double distance, double far,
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
        if (pixelShare <= 0 || far <= 0) {
            return out.append(", not drawn yet").toString();
        }
        double drawnAt = FarSize.depth(distance, far);
        if (drawnAt >= distance) {
            out.append(", at its true depth");
        } else {
            out.append(", drawn in at ").append(whole(drawnAt)).append(" b, past the chunks");
        }
        double outer = edge * BlackHoleFar.GLOW_OUTER;
        double drawn = FarSize.share(outer, distance, pixelShare, BlackHoleFar.MIN_PIXELS) / BlackHoleFar.GLOW_OUTER / pixelShare;
        double real = edge / distance / pixelShare;
        out.append(", shadow ").append(tenths(drawn)).append(" px round");
        if (drawn > real * 1.0001) {
            out.append(" (held at the floor, true ").append(hundredths(real)).append(" px)");
        }
        if (fade < 1) {
            out.append(", fading in ").append(part(fade));
        }
        double bright = fade * FarSize.dimming(outer, distance, pixelShare, BlackHoleFar.MIN_PIXELS, BlackHoleFar.DIMMEST);
        if (bright < fade) {
            out.append(", brightness ").append(part(bright));
        }
        return out.toString();
    }

    /** The second line: what the last frame in deep space drew of the far discs, what it left out of view, and what that cost. */
    public static String frame(int drawn, int culled, int drawCalls, int quads, long micros) {
        return "Last frame: " + drawn + " drawn, " + culled + " out of view, " + drawCalls + " draw calls, " + quads + " quads, " + micros
                + " \u00b5s";
    }

    /** After a black hole's size: out of view, so not drawn, or the segments its far disc is drawn in. */
    public static String drawnAs(boolean culled, int segments) {
        return culled ? ", out of view: not drawn" : ", " + segments + " segments";
    }

    /** After a black hole's detail: how much of the full look it shows, crossing over from the far disc; nothing for none. */
    public static String weight(double weight) {
        return weight <= 0 ? "" : weight >= 1 ? ", the full look" : ", the full look at " + part(weight);
    }

    /** After that: how far it has faded in since it came to the sight list, under 1 (after a jump or a teleport); nothing once in. */
    public static String coming(double share) {
        return share >= 1 ? "" : ", coming in " + part(share);
    }

    /**
     * The full look's line ({@code /vrphoto blackhole here}, {@code debug attractor}): out of view, or its detail, motes and cost, its
     * draw calls as {@code BlackHoleLook} counted them (3 strips, and 2 batches of motes when it has any).
     */
    public static String look(boolean culled, int segments, int rings, int motes, int quads, int calls, long micros) {
        return culled ? "Full look: out of view, not drawn"
                : "Full look: " + segments + " segments, " + rings + " rings, " + motes + " motes, " + quads + " quads, " + calls
                + " draw calls, " + micros
                + " \u00b5s";
    }

    /**
     * The end of a black hole's line: which way its disk lies ({@link BlackHoleDisk}), its yaw from east toward north, its tilt and
     * which way it turns seen from above.
     */
    public static String disk(BlackHoleDisk disk) {
        return ", disk yaw " + whole(disk.yaw()) + "\u00b0, tilt " + whole(disk.tilt()) + "\u00b0, turning "
                + (disk.spin() == 1 ? "clockwise" : "anticlockwise") + " from above";
    }

    private static String whole(double value) {
        return Long.toString(Math.round(value));
    }

    private static String tenths(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** A share known to lie between 0 and 1, never shown as either: one a hair under 1 reads "0.99", not "1.00". */
    static String part(double value) {
        return hundredths(Math.min(0.99, Math.max(0.01, value)));
    }

    private static String hundredths(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

}
