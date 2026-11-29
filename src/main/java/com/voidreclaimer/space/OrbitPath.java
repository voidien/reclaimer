package com.voidreclaimer.space;

import net.minecraft.world.phys.Vec3;

/**
 * The radial timing of an orbit round a pull: when something orbiting reaches a given distance from the middle, going out or coming in,
 * and when it next passes closest (black holes Phase 5, the orbit catch-up, the owner's answers {@code n1129d-bh5-catch-up} and
 * {@code n1129j-catchup-unsafe}: an orbit that was unloaded catches up along its whole path, the edge, the inner band and the reach
 * included). Pure inverse-square, as {@link OrbitMath#advance} is; pure, for unit tests. Nothing calls it yet: the path planner comes
 * next.
 */
public final class OrbitPath {
    private OrbitPath() {}

    /**
     * Below this eccentricity an orbit is a circle: it keeps its distance, so it has no radial events. Not smaller: a perfect circle's
     * eccentricity comes out about 1e-8 from rounding (the square root makes 1e-16 of it), and 1e-6 moves a 120-block orbit by a ten
     * thousandth of a block.
     */
    static final double CIRCLE = 1e-6;
    private static final int BISECTIONS = 200;
    /** How near either end of [rp, ra], as a share of the orbit's size, a distance counts as that end. */
    static final double ENDS = 1e-12;

    /**
     * An orbit's shape and where on it something is now, from its closest pass (periapsis), in the universal form: the distance
     * r(chi) = rp + e chi^2 C(alpha chi^2) and the time since the closest pass sqrt(GM) t(chi) = e chi^3 S(alpha chi^2) + rp chi
     * (Curtis, algorithm 3.3, from the closest pass, where the radial speed is 0), with Stumpff's S and C ({@link OrbitMath}).
     *
     * @param gm     the pull's strength, GM, in blocks cubed a second squared
     * @param rp     the closest pass's distance from the middle, in blocks: 0 for something falling straight in or out
     * @param e      the eccentricity: 0 a circle, under 1 an ellipse, 1 a parabola or a straight line, over 1 a hyperbola
     * @param alpha  the reciprocal of the semi-major axis: over 0 bound, 0 a parabola, under 0 not bound
     * @param tau0   the time since the closest pass, now, in seconds: under 0 while coming in (it is still to come)
     * @param period a lap's time in seconds; infinite when not bound
     */
    public record Conic(double gm, double rp, double e, double alpha, double tau0, double period) {
        /** The farthest pass's distance, in blocks; infinite when not bound. */
        public double ra() {
            return alpha > 0 ? 2 / alpha - rp : Double.POSITIVE_INFINITY;
        }

        /** Whether it keeps its distance: a circle has no radial events. */
        public boolean circle() {
            return e < CIRCLE;
        }

        /** The distance from the middle at universal anomaly {@code chi}, measured from the closest pass. */
        double r(double chi) {
            return rp + e * chi * chi * OrbitMath.stumpffC(alpha * chi * chi);
        }

        /** The seconds since the closest pass at universal anomaly {@code chi}. */
        double t(double chi) {
            double z = alpha * chi * chi;
            return (e * chi * chi * chi * OrbitMath.stumpffS(z) + rp * chi) / Math.sqrt(gm);
        }

        /**
         * The seconds from the closest pass, going out, to distance {@code r} (D(r)): NaN outside [rp, ra], where it never is. On an
         * ellipse it is at most half a lap, D(ra). By bisection on the universal anomaly, which r grows with on the way out.
         */
        public double sinceClosest(double r) {
            double ra = ra();
            // Within a hair of either end is that end: rounding puts a computed closest pass a hair off the true one, and at the farthest
            // the distance is flat, so bisection on it would miss the time by a hundred millionth.
            double slack = ENDS * Math.max(1.0, Double.isFinite(ra) ? ra : rp);
            if (!(r >= rp - slack) || !(r <= ra + slack)) {
                return Double.NaN;
            }
            if (r <= rp + slack) {
                return 0;
            }
            if (alpha > 0 && r >= ra - slack) {
                return period / 2;
            }
            double lo = 0;
            // On an ellipse the farthest pass is at chi = pi / sqrt(alpha); otherwise widen until it is past r.
            double hi = alpha > 0 ? Math.PI / Math.sqrt(alpha) : 1;
            if (alpha <= 0) {
                while (r(hi) < r) {
                    hi *= 2;
                }
            }
            for (int i = 0; i < BISECTIONS && hi - lo > 0; i++) {
                double mid = (lo + hi) / 2;
                if (mid == lo || mid == hi) {
                    break;
                }
                if (r(mid) < r) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            return t((lo + hi) / 2);
        }

        /**
         * The seconds from now until it is first at distance {@code radius}, going out ({@code outward}) or coming in; NaN when it never
         * is: a circle, a distance outside [rp, ra], or a pass it has already made on an orbit that is not bound.
         */
        public double firstAt(double radius, boolean outward) {
            if (circle()) {
                return Double.NaN;
            }
            double d = sinceClosest(radius);
            if (Double.isNaN(d)) {
                return Double.NaN;
            }
            double when = (outward ? d : -d) - tau0;
            if (when >= 0) {
                return when;
            }
            return alpha > 0 ? when + period : Double.NaN;
        }

        /** The seconds from now until its next closest pass; NaN for a circle, and for an orbit that is not bound and has made it. */
        public double nextClosest() {
            if (circle()) {
                return Double.NaN;
            }
            if (tau0 <= 0) {
                return -tau0;
            }
            return alpha > 0 ? period - tau0 : Double.NaN;
        }
    }

    /**
     * The conic of something at {@code at} going {@code velocity} round a pull of strength {@code gm} with its middle at {@code centre}:
     * its closest pass and eccentricity from the energy and the angular momentum (as {@link OrbitMath#elements}), and the time since its
     * closest pass from its distance now, before the pass while it comes in. Null at the middle or round no pull.
     */
    public static Conic of(double gm, Vec3 centre, Vec3 at, Vec3 velocity) {
        Vec3 out = at.subtract(centre);
        double distance = out.length();
        if (!(distance > 0) || !(gm > 0)) {
            return null;
        }
        double h2 = out.cross(velocity).lengthSqr();
        double energy = velocity.lengthSqr() / 2 - gm / distance;
        double e = Math.sqrt(Math.max(0, 1 + 2 * energy * h2 / (gm * gm)));
        double rp = h2 / gm / (1 + e);
        double alpha = 2 / distance - velocity.lengthSqr() / gm;
        double period = alpha > 0 ? 2 * Math.PI / Math.sqrt(gm * alpha * alpha * alpha) : Double.POSITIVE_INFINITY;
        Conic shape = new Conic(gm, rp, e, alpha, 0, period);
        if (shape.circle()) {
            return shape;
        }
        // Now is somewhere on [rp, ra]: rounding may put it a hair outside, so it is held to that span.
        double since = shape.sinceClosest(Math.min(Math.max(distance, rp), shape.ra()));
        double tau0 = out.dot(velocity) < 0 ? -since : since;
        return new Conic(gm, rp, e, alpha, tau0, period);
    }
}
