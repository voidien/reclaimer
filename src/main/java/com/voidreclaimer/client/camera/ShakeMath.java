package com.voidreclaimer.client.camera;

import com.voidreclaimer.flight.GForce;

/**
 * The crash shake's numbers (crash damage PR 2), pure for the tests: how strong a hit of so many g is, how far and how long it shakes the
 * view, and its shape over that time, a quick rise and a long fall.
 */
public final class ShakeMath {
    private ShakeMath() {}

    /** A hit at the safe speed of 5 blocks a second, in g: the lightest that shakes. */
    public static final double LIGHT_G = GForce.impact(5.0 / 20.0);
    /** A hit at 150 blocks a second, in g: the hardest shake. */
    public static final double FULL_G = GForce.impact(150.0 / 20.0);
    /** Degrees of the lightest shake and of the hardest, at strength 1. */
    public static final double LEAST_DEGREES = 0.4;
    public static final double MOST_DEGREES = 3.0;
    /** The share of a shake's time spent rising to its peak. */
    public static final double RISE = 0.06;

    /** How strong a hit of {@code g} is, 0 to 1. */
    public static double severity(double g) {
        if (g <= LIGHT_G) {
            return 0.0;
        }
        return Math.min(1.0, (g - LIGHT_G) / (FULL_G - LIGHT_G));
    }

    /** The shake's peak in degrees, for a hit of {@code severity} above 0, at the player's {@code strength}. */
    public static double degrees(double severity, double strength) {
        return (LEAST_DEGREES + (MOST_DEGREES - LEAST_DEGREES) * severity) * strength;
    }

    /** How long the shake lasts, in seconds. */
    public static double seconds(double severity) {
        return 0.3 + 0.9 * severity;
    }

    /** The shake's share of its peak at {@code u}, 0 to 1 of its time: a straight rise over {@link #RISE}, then a fall eased to 0. */
    public static double envelope(double u) {
        if (u <= 0.0 || u >= 1.0) {
            return 0.0;
        }
        if (u < RISE) {
            return u / RISE;
        }
        double fall = 1.0 - (u - RISE) / (1.0 - RISE);
        return fall * fall;
    }

    /** What is left, in degrees, of a shake of {@code degrees} lasting {@code seconds}, {@code elapsed} seconds in. */
    public static double left(double degrees, double seconds, double elapsed) {
        return seconds <= 0.0 ? 0.0 : degrees * envelope(elapsed / seconds);
    }
}
