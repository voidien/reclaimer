package com.voidreclaimer.space;

import net.minecraft.world.phys.Vec3;

/**
 * The radial timing of an orbit round a pull: when something orbiting reaches a given distance from the middle, going out or coming in,
 * and when it next passes closest (black holes Phase 5, the orbit catch-up, the owner's answers {@code n1129d-bh5-catch-up} and
 * {@code n1129j-catchup-unsafe}: an orbit that was unloaded catches up along its whole path, the edge, the inner band and the reach
 * included). Pure inverse-square, as {@link OrbitMath#advance} is; pure, for unit tests. The orbit catch-up's wake
 * ({@code ship/motion/ShipCatchUp}) walks it as a vessel wakes behind.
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

    /** A black hole as the path sees it: its middle, pull, edge, inner band's outer side and reach, in blocks. */
    public record Hole(Vec3 centre, double gm, double edge, double innerBand, double reach) {}

    /** A ball another black hole's reach fills, which a path stops at: its middle and radius. */
    public record Ball(Vec3 centre, double radius) {}

    /** Where a path may not go: the level's height limits (already less any margin) and other black holes' reaches. */
    public record Limits(double minY, double maxY, java.util.List<Ball> others) {
        public static final Limits NONE = new Limits(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, java.util.List.of());
    }

    /**
     * How a path ends (black holes Phase 5, n1129j-catchup-unsafe). A fixed set by design ({@code extension-points.md}, "Fixed sets"):
     * still round the black hole ({@code ON}), taken by its edge ({@code LOST}), gone out of its reach on a straight line ({@code LEFT}),
     * or stopped where it met a limit, another black hole's reach or the level's height ({@code CLIPPED}).
     */
    public enum Fate {
        ON, LOST, LEFT, CLIPPED
    }

    /** A span of the path, in seconds from its start, that something spends within the inner band (its hull's own reach added). */
    public record Window(double from, double to) {
        public double seconds() {
            return to - from;
        }
    }

    /**
     * A path's end: how it ends ({@code fate}), when ({@code endsAt}, seconds from its start: the time asked, or the crossing, or the
     * limit), where and how fast at that moment ({@code end}; for LOST, where it crossed the edge), where it left the reach for LEFT and
     * CLIPPED tails ({@code exit}, else null), and its spans in the inner band ({@code bandWindows}, in order).
     */
    public record Path(Fate fate, double endsAt, OrbitMath.Flight end, OrbitMath.Flight exit, java.util.List<Window> bandWindows) {}

    /** How many slices one span of a conic is looked at in for a crossing of a limit, before bisection finds it exactly. */
    private static final int LOOKS = 512;

    /**
     * Where something at {@code start} round {@code hole} goes in {@code seconds}, as the catch-up's path (the owner's answer
     * n1129j-catchup-unsafe: every vessel in reach, losses and all): on its conic, which {@link OrbitMath#advance} follows, until its
     * closest pass crosses the edge (LOST, at the crossing) or it goes out past the reach, after which no pull bends it and it goes on in a
     * straight line at the speed it left with (LEFT); either way it stops where it first meets {@code limits} (CLIPPED). Its spans within
     * the inner band are those of each closest pass under {@code innerBand + inset}, {@code inset} being how far its hull reaches from
     * its middle (the tides look at the hull, not the middle), cut to the path's own time. Something already outside the reach goes
     * straight from the start; something at the middle or inside the edge is lost at once. Pure.
     */
    public static Path walk(Hole hole, OrbitMath.Flight start, double seconds, Limits limits, double inset) {
        double t = Math.max(0, seconds);
        double now = start.at().distanceTo(hole.centre());
        if (!(now > hole.edge())) {
            return new Path(Fate.LOST, 0, start, null, java.util.List.of());
        }
        if (now > hole.reach()) {
            return tail(start, 0, t, limits, start, java.util.List.of());
        }
        Conic conic = of(hole.gm(), hole.centre(), start.at(), start.velocity());
        double exit = Double.NaN;
        if (conic != null && !conic.circle() && !(conic.ra() <= hole.reach())) {
            exit = conic.firstAt(hole.reach(), true);
        }
        double lost = Double.NaN;
        if (conic != null && !conic.circle() && conic.rp() <= hole.edge()) {
            lost = conic.firstAt(hole.edge(), false);
        }
        double stop = t;
        Fate fate = Fate.ON;
        if (!Double.isNaN(lost) && lost <= stop && (Double.isNaN(exit) || lost <= exit)) {
            stop = lost;
            fate = Fate.LOST;
        } else if (!Double.isNaN(exit) && exit <= stop) {
            stop = exit;
            fate = Fate.LEFT;
        }
        // A limit met on the conic before then stops it there.
        double clip = firstLimit(hole, start, conic, stop, limits);
        java.util.List<Window> windows = windows(conic, hole.innerBand() + inset, Double.isNaN(clip) ? stop : clip);
        if (!Double.isNaN(clip)) {
            return new Path(Fate.CLIPPED, clip, OrbitMath.advance(hole.gm(), hole.centre(), start.at(), start.velocity(), clip), null, windows);
        }
        OrbitMath.Flight there = OrbitMath.advance(hole.gm(), hole.centre(), start.at(), start.velocity(), stop);
        if (fate == Fate.LEFT) {
            return tail(there, stop, t, limits, there, windows);
        }
        return new Path(fate, stop, there, null, windows);
    }

    /**
     * Where {@code path}, walked from {@code start} round {@code hole}, is {@code t} seconds from its start: on its conic, then, once it
     * has left the reach (a LEFT tail, or a CLIPPED one met on the tail), on the straight line it leaves on, at the speed it leaves with.
     * Pure. The catch-up's dust looks follow it (the wake's review, finding 8: they followed the conic past the exit).
     */
    public static Vec3 at(Hole hole, OrbitMath.Flight start, Path path, double t) {
        return flight(hole, start, path, t).at();
    }

    /** As {@link #at}, with how fast it goes there: its conic's speed, or on the straight tail the speed it left with. Pure. */
    public static OrbitMath.Flight flight(Hole hole, OrbitMath.Flight start, Path path, double t) {
        if (path.exit() != null) {
            Vec3 v = path.end().velocity();
            double speed = v.length();
            // The tail runs straight from the exit to the end, so the exit's second is the end's, less the tail's length at its speed.
            double out = speed > 0 ? path.endsAt() - path.end().at().distanceTo(path.exit().at()) / speed : path.endsAt();
            if (t >= out) {
                return new OrbitMath.Flight(path.exit().at().add(v.scale(t - out)), v);
            }
        }
        return OrbitMath.advance(hole.gm(), hole.centre(), start.at(), start.velocity(), t);
    }

    /** The straight tail from {@code from} at second {@code at} to second {@code until}, stopped at the first limit it meets. */
    private static Path tail(OrbitMath.Flight from, double at, double until, Limits limits, OrbitMath.Flight exit, java.util.List<Window> windows) {
        Vec3 v = from.velocity();
        double first = Double.POSITIVE_INFINITY;
        if (v.y > 0 && Double.isFinite(limits.maxY())) {
            first = Math.min(first, (limits.maxY() - from.at().y) / v.y);
        } else if (v.y < 0 && Double.isFinite(limits.minY())) {
            first = Math.min(first, (limits.minY() - from.at().y) / v.y);
        }
        for (Ball ball : limits.others()) {
            first = Math.min(first, entry(from.at(), v, ball));
        }
        double left = until - at;
        if (first >= 0 && first <= left) {
            return new Path(Fate.CLIPPED, at + first, new OrbitMath.Flight(from.at().add(v.scale(first)), v), exit, windows);
        }
        return new Path(Fate.LEFT, until, new OrbitMath.Flight(from.at().add(v.scale(left)), v), exit, windows);
    }

    /** The seconds until a straight line from {@code p} at {@code v} first enters {@code ball}; infinite when it never does. */
    static double entry(Vec3 p, Vec3 v, Ball ball) {
        Vec3 d = p.subtract(ball.centre());
        double a = v.lengthSqr();
        double b = 2 * d.dot(v);
        double c = d.lengthSqr() - ball.radius() * ball.radius();
        if (c <= 0) {
            return 0;
        }
        double disc = b * b - 4 * a * c;
        if (a == 0 || disc < 0) {
            return Double.POSITIVE_INFINITY;
        }
        double first = (-b - Math.sqrt(disc)) / (2 * a);
        return first >= 0 ? first : Double.POSITIVE_INFINITY;
    }

    /**
     * The first second in [0, {@code until}] at which the conic meets a limit (the level's height, another reach), NaN if none: looked
     * at in {@link #LOOKS} slices of one lap at most (a bound orbit that meets none in a lap never will), then found by bisection.
     */
    private static double firstLimit(Hole hole, OrbitMath.Flight start, Conic conic, double until, Limits limits) {
        if (!Double.isFinite(limits.minY()) && !Double.isFinite(limits.maxY()) && limits.others().isEmpty()) {
            return Double.NaN;
        }
        double span = conic != null && conic.alpha() > 0 ? Math.min(until, conic.period()) : until;
        double step = span / LOOKS;
        double before = 0;
        for (int i = 1; i <= LOOKS && step > 0; i++) {
            double at = step * i;
            if (outside(hole, start, at, limits)) {
                double lo = before, hi = at;
                for (int k = 0; k < 60; k++) {
                    double mid = (lo + hi) / 2;
                    if (outside(hole, start, mid, limits)) {
                        hi = mid;
                    } else {
                        lo = mid;
                    }
                }
                return hi;
            }
            before = at;
        }
        return Double.NaN;
    }

    private static boolean outside(Hole hole, OrbitMath.Flight start, double at, Limits limits) {
        Vec3 p = OrbitMath.advance(hole.gm(), hole.centre(), start.at(), start.velocity(), at).at();
        if (p.y > limits.maxY() || p.y < limits.minY()) {
            return true;
        }
        for (Ball ball : limits.others()) {
            if (p.distanceTo(ball.centre()) <= ball.radius()) {
                return true;
            }
        }
        return false;
    }

    /** The spans in [0, {@code until}] within {@code band} of the middle: each closest pass under it, from D(band) before to D(band) after. */
    static java.util.List<Window> windows(Conic conic, double band, double until) {
        java.util.List<Window> out = new java.util.ArrayList<>();
        if (conic == null || until <= 0 || !(conic.rp() < band)) {
            return out;
        }
        if (conic.circle()) {
            out.add(new Window(0, until));
            return out;
        }
        // Past the farthest pass the whole lap is in the band.
        double half = band >= conic.ra() ? conic.period() / 2 : conic.sinceClosest(band);
        double pass = -conic.tau0();
        while (pass - half < until) {
            double from = Math.max(0, pass - half), to = Math.min(until, pass + half);
            if (to > from) {
                out.add(new Window(from, to));
            }
            if (!(conic.alpha() > 0)) {
                break;
            }
            pass += conic.period();
        }
        return out;
    }
}
