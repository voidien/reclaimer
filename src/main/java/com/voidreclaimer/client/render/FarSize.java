package com.voidreclaimer.client.render;

/**
 * How big and how bright something far off is drawn (black holes Phase 3 PR 2, the far disc and ring): at its true size on screen, but
 * never under a few pixels, so a far small black hole is a faint speck and a large one a clear disc; and fading out over the last stretch
 * of its sight, so it never pops. Pure, so it is unit-tested.
 */
public final class FarSize {
    private FarSize() {}

    /**
     * The radius to draw, as a share of the distance it is drawn at: its true one, {@code radius / distance}, or {@code minPixels} pixels'
     * worth if that is more. {@code pixelShare} is one pixel's height as a share of the distance, 2 / (the projection's y scale times the
     * screen's height in pixels).
     */
    public static double share(double radius, double distance, double pixelShare, double minPixels) {
        double real = distance <= 0 ? Double.MAX_VALUE : radius / distance;
        return Math.max(real, pixelShare * minPixels);
    }

    /** How much dimmer a mark held at the floor is: 1 at its true size, down to {@code dimmest} for one far under it. */
    public static double dimming(double radius, double distance, double pixelShare, double minPixels, double dimmest) {
        double real = distance <= 0 ? Double.MAX_VALUE : radius / distance;
        double floor = pixelShare * minPixels;
        return real >= floor ? 1.0 : Math.max(dimmest, real / floor);
    }

    /**
     * How far from the camera a point {@code distance} out is drawn (black holes Phase 4, depth compression): where it is out to half of
     * {@code far}, the projection's far plane (four render distances, so two render distances: past every loaded chunk), then pulled in
     * smoothly, at the same slope where it starts, toward 0.95 of {@code far}, never past it. Moved along its own line from the camera, a
     * point stays on its true pixel, and an edge between two such points stays the line between the same pixels; the world within two
     * render distances meets it at its true depth.
     */
    public static double depth(double distance, double far) {
        double from = far * 0.5;
        if (distance <= from) {
            return distance;
        }
        double room = far * 0.95 - from;
        return from + room * (1.0 - Math.exp(-(distance - from) / room));
    }

    /** What to scale a point {@code distance} from the camera by to draw it at its {@link #depth}: 1 where it is drawn where it is. */
    public static double squeeze(double distance, double far) {
        return distance <= 1e-6 ? 1.0 : depth(distance, far) / distance;
    }

    /**
     * Segments round a far disc {@code pixelRadius} round on screen: the fewest from 8 to 48 whose straight pieces stray under half a
     * pixel from the circle (the sagitta, R (1 - cos(pi / n))), or 48 when none does; 8 for 0 or NaN (the page's default,
     * {@code n1128q-bh4-lod}).
     */
    public static int segments(double pixelRadius) {
        if (!(pixelRadius > 0)) {
            return 8;
        }
        double cos = 1 - 0.5 / pixelRadius;
        if (cos <= -1) {
            return 8;
        }
        double fewest = Math.ceil(Math.PI / Math.acos(cos) - 1e-9);
        return (int) Math.max(8, Math.min(48, fewest));
    }

    /**
     * How far a black hole new to the sight list has faded in, {@code ticks} after it came, over {@code over} ticks: from 0 to 1,
     * smoothly. One that came already fading at its sight's edge ({@code fadeOnEntry} under 1, {@link #fade}) shows at once, as that
     * fade brings it in; so it is never faded twice. The list comes at most once a second, so after a jump or a teleport a black hole
     * would otherwise pop in at full strength (the page's default, {@code n1128q-bh4-appear}).
     */
    public static double appear(double ticks, double over, double fadeOnEntry) {
        if (fadeOnEntry < 1 || ticks >= over) {
            return 1;
        }
        if (!(ticks > 0)) {
            return 0;
        }
        double t = ticks / over;
        return t * t * (3 - 2 * t);
    }

    /** From 1 to 0 over the last {@code over} share of {@code sight}: 1 well inside it, 0 at it and past it, and 0 for a sight of 0. */
    public static double fade(double distance, double sight, double over) {
        if (sight <= 0 || distance >= sight) {
            return 0.0;
        }
        double from = sight * (1.0 - over);
        return distance <= from ? 1.0 : (sight - distance) / (sight - from);
    }
}
