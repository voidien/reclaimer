package com.voidreclaimer.space;

import net.minecraft.world.phys.Vec3;

/**
 * The maths of a black hole's pull, config-free so it is unit tested (`docs/design/plans.md`, "Black holes and the Matter Extractor",
 * the owner's starting numbers of 2026-11-08). Everything scales from the edge radius r: the pull's strength GM is set so a body with
 * {@link #ESCAPE_THRUST} of thrust can just escape at three edge radii, and nothing pulls beyond {@link #REACH} edge radii.
 */
public final class OrbitMath {
    /** Blocks a second squared: a starter Drone's thrust. */
    public static final double ESCAPE_THRUST = 12.0;
    /** In edge radii: where that thrust just escapes, and how far the pull reaches. */
    public static final double NO_RETURN = 3.0;
    public static final double REACH = 20.0;

    private OrbitMath() {}

    /** GM for an edge radius {@code r}: {@link #ESCAPE_THRUST} x (3 r) squared. */
    public static double strength(double edge) {
        double noReturn = NO_RETURN * edge;
        return ESCAPE_THRUST * noReturn * noReturn;
    }

    /**
     * How far out a body with {@code thrust} blocks a second squared of thrust can no longer get away from a pull of {@code gm}: where
     * the pull, GM over the distance squared, is as strong as its thrust, sqrt(GM / thrust) (its point of no return); infinitely far
     * for a body with none.
     */
    public static double noReturn(double gm, double thrust) {
        return thrust <= 0 ? Double.POSITIVE_INFINITY : Math.sqrt(gm / thrust);
    }

    /**
     * How deep {@code distance} blocks from a black hole's middle lies in its inner band, where hull blocks break: 0 at the band's outer
     * side, {@code band} blocks out, rising evenly to 1 at the edge, {@code edge} blocks out, and 1 inside it; 0 beyond the band.
     */
    public static double depth(double distance, double edge, double band) {
        if (distance >= band) {
            return 0.0;
        }
        if (distance <= edge || band <= edge) {
            return 1.0;
        }
        return (band - distance) / (band - edge);
    }

    /** The speed of a circular orbit {@code distance} blocks out, in blocks a second. */
    public static double circularSpeed(double gm, double distance) {
        return distance <= 0 ? 0 : Math.sqrt(gm / distance);
    }

    /**
     * The orbit's semi-major axis, in blocks, for something {@code distance} out going {@code speed} (vis-viva: 1/a = 2/r - v^2/GM);
     * infinite when it is not bound, going fast enough to leave.
     */
    public static double semiMajorAxis(double gm, double distance, double speed) {
        double inverse = 2 / distance - speed * speed / gm;
        return inverse <= 0 ? Double.POSITIVE_INFINITY : 1 / inverse;
    }

    /** Seconds for one lap of an orbit with semi-major axis {@code a}: 2 pi sqrt(a^3 / GM); infinite for one not bound. */
    public static double lapSeconds(double gm, double a) {
        return Double.isInfinite(a) ? Double.POSITIVE_INFINITY : 2 * Math.PI * Math.sqrt(a * a * a / gm);
    }

    /**
     * The change in speed, in blocks a second, a pull toward {@code centre} gives something at {@code at} over {@code seconds}: GM over
     * the distance squared, toward the centre; nothing within a hundredth of a block of it, nor beyond {@code reach}.
     */
    public static Vec3 pull(Vec3 centre, Vec3 at, double gm, double reach, double seconds) {
        Vec3 toward = centre.subtract(at);
        double distance = toward.length();
        if (distance < 0.01 || distance > reach) {
            return Vec3.ZERO;
        }
        return toward.scale(gm / (distance * distance * distance) * seconds);
    }
}
