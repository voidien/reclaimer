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
     * The speed that, going straight out from {@code distance} blocks, just reaches {@code reach}, past which nothing pulls (black holes
     * Phase 5, the owner's answer n1129d-bh5-reach): sqrt(2 GM (1/r - 1/reach)); 0 at or past the reach, and at the middle. Going
     * sideways is another matter: a circle at 0.8 of the reach is faster than this and never leaves; {@link #boundWithin} decides.
     */
    public static double escapeSpeed(double gm, double distance, double reach) {
        return distance <= 0 || distance >= reach ? 0.0 : Math.sqrt(2 * gm * (1 / distance - 1 / reach));
    }

    /**
     * Whether {@code orbit} stays round its black hole when the pull stops at {@code reach}: bound, and its farthest pass within the reach,
     * as {@link OrbitRules#judge} counts it (its {@code leavesReach} is this one's opposite), since past the reach nothing pulls it back.
     */
    public static boolean boundWithin(Elements orbit, double reach) {
        return orbit.bound() && orbit.apoapsis() <= reach;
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
     * The orbit something travels round a pull, as it would keep it if nothing but the pull acted on it from now on (the osculating
     * orbit: a thruster's push, or leaving the pull's reach, changes it). Distances are in blocks from the pull's middle, speeds in blocks
     * a second.
     *
     * @param distance      how far out it is now
     * @param speed         how fast it goes
     * @param radialSpeed   how fast it moves away from the middle: negative while it falls toward it
     * @param circularSpeed the speed of a circular orbit at this distance
     * @param escapeSpeed   the speed that just gets away from here, the circle's times the square root of two
     * @param bound         whether it stays: it goes slower than the escape speed. If not, {@code semiMajorAxis}, {@code apoapsis} and
     *                      {@code period} are infinite
     * @param semiMajorAxis half the orbit's longest width
     * @param eccentricity  0 for a circle, between 0 and 1 for an ellipse, 1 or more for an orbit that is not bound; 1 for a straight line
     * @param periapsis     its closest pass to the middle, for an orbit that is not bound as well: 0 for something going straight in or out
     * @param apoapsis      its farthest pass
     * @param period        seconds for one lap
     */
    public record Elements(double distance, double speed, double radialSpeed, double circularSpeed, double escapeSpeed, boolean bound,
                           double semiMajorAxis, double eccentricity, double periapsis, double apoapsis, double period) {}

    /**
     * The orbit of something at {@code at} going {@code velocity} round a pull of strength {@code gm} with its middle at {@code centre}:
     * the semi-major axis from vis-viva ({@link #semiMajorAxis}), the eccentricity from the energy and the angular momentum
     * (e squared = 1 + 2 E h squared / GM squared), the closest pass as h squared / GM over 1 + e, and the farthest as the axis' two
     * ends less the closest. Something exactly at the middle, or round no pull, has no orbit: not bound, a straight line.
     */
    public static Elements elements(double gm, Vec3 centre, Vec3 at, Vec3 velocity) {
        Vec3 out = at.subtract(centre);
        double distance = out.length();
        double speed = velocity.length();
        if (distance <= 0 || gm <= 0) {
            return new Elements(distance, speed, 0, 0, 0, false, Double.POSITIVE_INFINITY, 1, 0, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
        }
        double circular = circularSpeed(gm, distance);
        double a = semiMajorAxis(gm, distance, speed);
        double momentum = out.cross(velocity).lengthSqr();
        double energy = speed * speed / 2 - gm / distance;
        double eccentricity = Math.sqrt(Math.max(0, 1 + 2 * energy * momentum / (gm * gm)));
        double periapsis = momentum / gm / (1 + eccentricity);
        boolean bound = !Double.isInfinite(a);
        double apoapsis = bound ? 2 * a - periapsis : Double.POSITIVE_INFINITY;
        return new Elements(distance, speed, out.dot(velocity) / distance, circular, circular * Math.sqrt(2), bound, a, eccentricity, periapsis, apoapsis,
                lapSeconds(gm, a));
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
