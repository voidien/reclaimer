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

    /** From 1 to 0 over the last {@code over} share of {@code sight}: 1 well inside it, 0 at it and past it, and 0 for a sight of 0. */
    public static double fade(double distance, double sight, double over) {
        if (sight <= 0 || distance >= sight) {
            return 0.0;
        }
        double from = sight * (1.0 - over);
        return distance <= from ? 1.0 : (sight - distance) / (sight - from);
    }
}
