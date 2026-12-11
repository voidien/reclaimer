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
     * A body's point of no return, in blocks from a black hole's middle, as the HUD and the Orbital Computer show it: {@link #noReturn}
     * held between the black hole's {@code edge}, where a body strong enough to get out anywhere is still taken, and its {@code reach},
     * so a body with no thrust is past it anywhere the pull is felt.
     */
    public static double noReturn(double gm, double thrust, double edge, double reach) {
        return Math.max(edge, Math.min(reach, noReturn(gm, thrust)));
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

    /** Where something is and how fast it goes, in blocks and blocks a second about the world's axes. */
    public record Flight(Vec3 at, Vec3 velocity) {}

    /**
     * Where something at {@code at} going {@code velocity} round a pull of strength {@code gm} with its middle at {@code centre} is
     * {@code seconds} later, and how fast it goes then, by Kepler's laws (black holes Phase 5, the owner's answer
     * {@code n1129d-bh5-catch-up}: an orbit that was unloaded catches up when it loads). Pure inverse-square, as {@link #pull} is
     * inside its reach: the path of an orbit whose farthest pass leaves the reach is not this one ({@link #boundWithin}). Any orbit,
     * ellipse, parabola or hyperbola, by the universal variable and Stumpff's functions (Curtis, "Orbital Mechanics for Engineering
     * Students", algorithms 3.3 and 3.4), solved by Newton's method; a bound orbit goes round its whole laps first, so days away cost
     * no more than a lap. Something at the middle, round no pull or with no time, stays as it is; a straight line through the middle
     * (no angular momentum) is followed as the conic it is, up to the middle.
     */
    public static Flight advance(double gm, Vec3 centre, Vec3 at, Vec3 velocity, double seconds) {
        Vec3 r0 = at.subtract(centre);
        double distance = r0.length();
        if (distance <= 0 || seconds == 0 || !Double.isFinite(seconds)) {
            return new Flight(at, velocity);
        }
        if (gm <= 0) {
            return new Flight(at.add(velocity.scale(seconds)), velocity);
        }
        double rootMu = Math.sqrt(gm);
        double radial = r0.dot(velocity) / distance;
        // The reciprocal of the semi-major axis: above 0 bound, 0 a parabola, below 0 a hyperbola.
        double alpha = 2.0 / distance - velocity.lengthSqr() / gm;
        double dt = seconds;
        if (alpha > 1e-12) {
            double period = 2 * Math.PI / Math.sqrt(gm * alpha * alpha * alpha);
            dt = dt % period;
        }
        double chi = universalAnomaly(dt, distance, radial, alpha, rootMu);
        double z = alpha * chi * chi;
        double f = 1 - chi * chi / distance * stumpffC(z);
        double g = dt - chi * chi * chi / rootMu * stumpffS(z);
        Vec3 r = r0.scale(f).add(velocity.scale(g));
        double after = r.length();
        if (after <= 0) {
            return new Flight(centre, velocity);
        }
        double fDot = rootMu / (after * distance) * (alpha * chi * chi * chi * stumpffS(z) - chi);
        double gDot = 1 - chi * chi / after * stumpffC(z);
        return new Flight(centre.add(r), r0.scale(fDot).add(velocity.scale(gDot)));
    }

    /** The universal anomaly after {@code dt} seconds, by Newton's method from Chobotov's first guess (Curtis, algorithm 3.3). */
    private static double universalAnomaly(double dt, double r0, double radial, double alpha, double rootMu) {
        double chi = rootMu * Math.abs(alpha) * dt;
        if (Math.abs(alpha) < 1e-12) {
            // A parabola: no first guess from the axis; a straight line's distance over the starting distance's root is close enough.
            chi = rootMu * dt / r0;
        }
        for (int i = 0; i < 200; i++) {
            double z = alpha * chi * chi;
            double c = stumpffC(z);
            double s = stumpffS(z);
            double fn = r0 * radial / rootMu * chi * chi * c + (1 - alpha * r0) * chi * chi * chi * s + r0 * chi - rootMu * dt;
            double dfn = r0 * radial / rootMu * chi * (1 - alpha * chi * chi * s) + (1 - alpha * r0) * chi * chi * c + r0;
            double step = fn / dfn;
            chi -= step;
            if (Math.abs(step) < 1e-12 * Math.max(1.0, Math.abs(chi))) {
                break;
            }
        }
        return chi;
    }

    /** Stumpff's S: (sqrt z - sin sqrt z) / sqrt z cubed, and its hyperbolic and limiting forms. */
    static double stumpffS(double z) {
        if (z > 1e-8) {
            double q = Math.sqrt(z);
            return (q - Math.sin(q)) / (q * q * q);
        }
        if (z < -1e-8) {
            double q = Math.sqrt(-z);
            return (Math.sinh(q) - q) / (q * q * q);
        }
        return 1.0 / 6 - z / 120;
    }

    /** Stumpff's C: (1 - cos sqrt z) / z, and its hyperbolic and limiting forms. */
    static double stumpffC(double z) {
        if (z > 1e-8) {
            return (1 - Math.cos(Math.sqrt(z))) / z;
        }
        if (z < -1e-8) {
            return (Math.cosh(Math.sqrt(-z)) - 1) / -z;
        }
        return 0.5 - z / 24;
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
