package com.voidreclaimer.space;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * The Orbital Computer's maths (`docs/design/plans.md`, "Black holes and the Matter Extractor", "The Orbital Computer", PR 1): from a
 * pull's middle, where something is and how fast it goes, its readouts (its speed and the circle's speed there, its closest and farthest
 * passes, a lap's time, whether its path dips inside its point of no return, and the speed to add for a circle here, which way and how
 * long a burn) and points of its predicted path, for drawing. Two kinds of pull: a black hole's, GM over the distance squared
 * ({@link OrbitMath}), whose path is a Kepler conic, and a big rock's natural gravity, a constant pull toward its middle out to its reach
 * (`docs/design/world-and-dust.md`, "Natural gravity"), whose passes come from its energy and angular momentum and whose path from a short
 * step-by-step run of the same pull. Pure and config-free, for unit tests; it runs every frame on the client, so every loop is bounded.
 */
public final class OrbitPlot {
    /** The most points a path is drawn with, whatever is asked. */
    public static final int MOST_POINTS = 256;
    /** A rock's run: steps over one lap of the circle at its passes' mean distance, and the most steps it takes (four such laps). */
    static final int STEPS_PER_LAP = 96;
    static final int MOST_STEPS = 4 * STEPS_PER_LAP;
    /** Halvings a pass is found to: far below a block for any distance a reach allows. */
    private static final int BISECTIONS = 60;
    /** Below this eccentricity a conic is drawn as a circle, from where it is (as {@code OrbitPath.CIRCLE}). */
    private static final double CIRCLE = 1e-6;
    /** Angular momentum squared, as a share of GM r, below which a path counts as a straight line through the middle. */
    private static final double STRAIGHT = 1e-9;

    private OrbitPlot() {}

    /**
     * A black hole as the Orbital Computer sees it.
     *
     * @param centre its middle
     * @param gm     its pull's strength, GM, in blocks cubed a second squared
     * @param edge   its edge's radius, in blocks: what passes are measured from
     * @param reach  how far its pull reaches, in blocks
     */
    public record Hole(Vec3 centre, double gm, double edge, double reach) {}

    /**
     * A big rock's natural gravity as the Orbital Computer sees it: a constant pull toward its middle.
     *
     * @param centre       its middle
     * @param acceleration its pull, in blocks a second squared, the same anywhere in its reach
     * @param radius       the furthest its rock reaches from its middle, in blocks: what passes are measured from
     * @param reach        how far its pull reaches, in blocks
     */
    public record Rock(Vec3 centre, double acceleration, double radius, double reach) {
        /** The same rock pulling {@code share} as hard: what a vessel feels whose Artificial Mass is that share of its weight. */
        public Rock pulling(double share) {
            return new Rock(centre, acceleration * share, radius, reach);
        }
    }

    /**
     * The big rock whose natural gravity holds a body or a vessel's middle at {@code at}, from the fields there ({@link NaturalFields#at}; the plan's PR (7), on both sides since the vessel's readout round a rock),
     * as the computer sees it: the one with the nearest middle, its pull in blocks a second squared, its size its smooth shape's
     * (its field's radius over the field's reach as a multiple of the farthest its rock reaches, {@code reach}, over the surface
     * noise's most, {@link com.voidreclaimer.asteroid.AsteroidBody#OUTER}), its reach its field's radius. None with no field there. The farthest a bulge reaches
     * would put a body flying low over the rest of the rock inside it, with no path to draw.
     */
    @Nullable
    public static Rock nearestRock(List<GravityFields.Field> fields, Vec3 at, double reach) {
        GravityFields.Field nearest = null;
        for (GravityFields.Field field : fields) {
            if (field.mode() == GravityMode.POINT && field.box() == null
                    && (nearest == null || field.centre().distanceToSqr(at) < nearest.centre().distanceToSqr(at))) {
                nearest = field;
            }
        }
        if (nearest == null || !(reach > 0.0)) {
            return null;
        }
        double perSecond = com.voidreclaimer.api.body.FlightStats.TICKS_PER_SECOND;
        return new Rock(nearest.centre(), nearest.pull(at).length() * perSecond * perSecond, nearest.radius() / reach / com.voidreclaimer.asteroid.AsteroidBody.OUTER, nearest.radius());
    }


    /**
     * The speed to add to fly a circle where something is: the circle's speed straight across the line to the middle, in the plane it
     * flies in, less its velocity now.
     *
     * @param prograde how much along its way round the middle: over 0 speed up (prograde), under 0 slow down (retrograde)
     * @param radial   how much along the line from the middle: over 0 outward, under 0 inward; always its radial speed's opposite
     * @param change   the same in world axes, for a mark to point at
     * @param seconds  how long a burn at the thrust given takes, the change's size over the thrust; infinite with no thrust
     */
    public record Burn(double prograde, double radial, Vec3 change, double seconds) {
        /** The speed to add, in blocks a second. */
        public double size() {
            return change.length();
        }
    }

    /**
     * The five readouts of an orbit (the owner's answer {@code n1211b-orb-readout}).
     *
     * @param speed        how fast it goes, in blocks a second
     * @param circleSpeed  the speed of a circle where it is
     * @param closest      its closest pass, in blocks out from the hole's edge or the rock's radius; under 0 when it meets them
     * @param farthest     its farthest pass, the same way; infinite when not bound
     * @param lap          seconds for one lap; infinite when it does not come round ({@code returns} false), or, round a rock, when the
     *                     run took no whole lap
     * @param returns      whether it comes round again: bound, its farthest pass within the reach and its closest outside the edge or
     *                     the rock
     * @param noReturn     its point of no return for the thrust given, in blocks from the middle, never inside the edge nor past the reach
     *                     ({@link OrbitMath#noReturn(double, double, double, double)}); 0 round a rock, whose pull has none
     * @param dipsNoReturn whether its closest pass lies on or inside the point of no return; never round a rock
     * @param burn         the speed to add for a circle here
     */
    public record Readout(double speed, double circleSpeed, double closest, double farthest, double lap, boolean returns, double noReturn,
                          boolean dipsNoReturn, Burn burn) {}

    /**
     * Points of a predicted path, from where it is now, in world positions.
     *
     * @param points      the path's points, the first where it is now: one lap round (ending about where it started), or up to where it
     *                    is cut
     * @param meetsEdge   whether it is cut where it meets the hole's edge or the rock
     * @param leavesReach whether it is cut where it leaves the pull's reach
     */
    public record Path(List<Vec3> points, boolean meetsEdge, boolean leavesReach) {}

    /** The readouts of something at {@code at} going {@code velocity} round {@code hole}, with {@code thrust} blocks a second squared. */
    public static Readout readout(Hole hole, Vec3 at, Vec3 velocity, double thrust) {
        OrbitMath.Elements orbit = OrbitMath.elements(hole.gm(), hole.centre(), at, velocity);
        boolean returns = OrbitMath.boundWithin(orbit, hole.reach()) && orbit.periapsis() > hole.edge();
        double noReturn = OrbitMath.noReturn(hole.gm(), thrust, hole.edge(), hole.reach());
        return new Readout(orbit.speed(), orbit.circularSpeed(), orbit.periapsis() - hole.edge(),
                orbit.bound() ? orbit.apoapsis() - hole.edge() : Double.POSITIVE_INFINITY, returns ? orbit.period() : Double.POSITIVE_INFINITY,
                returns, noReturn, orbit.periapsis() <= noReturn, burn(at.subtract(hole.centre()), velocity, orbit.circularSpeed(), thrust));
    }

    /**
     * The readouts of something at {@code at} going {@code velocity} round {@code rock}, with {@code thrust} blocks a second squared: its
     * passes exact ({@link #rockPasses}), its lap from {@link #path(Rock, Vec3, Vec3)}'s run.
     */
    public static Readout readout(Rock rock, Vec3 at, Vec3 velocity, double thrust) {
        Vec3 out = at.subtract(rock.centre());
        double distance = out.length();
        double circle = rockCircleSpeed(rock.acceleration(), distance);
        double[] passes = rockPasses(rock.acceleration(), out, velocity);
        boolean bound = passes[1] <= rock.reach();
        boolean returns = bound && passes[0] > rock.radius();
        double lap = returns ? run(rock, at, velocity, null) : Double.POSITIVE_INFINITY;
        return new Readout(velocity.length(), circle, passes[0] - rock.radius(), bound ? passes[1] - rock.radius() : Double.POSITIVE_INFINITY,
                lap, returns, 0.0, false, burn(out, velocity, circle, thrust));
    }

    /** The speed of a circle {@code distance} blocks from the middle of a constant pull of {@code acceleration}: sqrt(a r). */
    public static double rockCircleSpeed(double acceleration, double distance) {
        return acceleration <= 0 || distance <= 0 ? 0.0 : Math.sqrt(acceleration * distance);
    }

    /**
     * The closest and farthest pass, in blocks from the middle, of something {@code out} from the middle of a constant pull of
     * {@code acceleration} going {@code velocity}, were the pull to reach everywhere: the two distances where its radial speed is 0, the
     * roots of 2 E r^2 - 2 a r^3 - h^2 (E its energy, v^2 / 2 + a r, and h its angular momentum), one each side of where it is, found by
     * halving. With no pull: its closest approach to the middle on a straight line, and infinity.
     */
    public static double[] rockPasses(double acceleration, Vec3 out, Vec3 velocity) {
        double distance = out.length();
        double h2 = out.cross(velocity).lengthSqr();
        if (acceleration <= 0 || distance <= 0) {
            double closest = velocity.lengthSqr() > 0 && out.dot(velocity) < 0 ? Math.sqrt(h2 / velocity.lengthSqr()) : distance;
            return new double[] {closest, Double.POSITIVE_INFINITY};
        }
        double energy = velocity.lengthSqr() / 2 + acceleration * distance;
        double lo = 0;
        double hi = distance;
        for (int i = 0; i < BISECTIONS; i++) {
            double mid = (lo + hi) / 2;
            if (turning(energy, acceleration, h2, mid) >= 0) {
                hi = mid;
            } else {
                lo = mid;
            }
        }
        double closest = (lo + hi) / 2;
        lo = distance;
        hi = Math.max(distance, energy / acceleration);
        for (int i = 0; i < BISECTIONS; i++) {
            double mid = (lo + hi) / 2;
            if (turning(energy, acceleration, h2, mid) >= 0) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return new double[] {closest, (lo + hi) / 2};
    }

    /** 2 E r^2 - 2 a r^3 - h^2: r^2 times the radial speed squared at {@code r}, under 0 where it cannot go. */
    private static double turning(double energy, double acceleration, double h2, double r) {
        return 2 * energy * r * r - 2 * acceleration * r * r * r - h2;
    }

    /**
     * The speed to add to fly a circle of speed {@code circle} {@code out} from the middle, going {@code velocity}, with {@code thrust}:
     * the circle goes round the way it goes now, in its plane; one going straight in or out (or at rest) is sent round sideways, about
     * the world's up where it can be, else about east.
     */
    static Burn burn(Vec3 out, Vec3 velocity, double circle, double thrust) {
        double distance = out.length();
        if (distance <= 0) {
            return new Burn(0, 0, Vec3.ZERO, 0);
        }
        Vec3 radial = out.scale(1 / distance);
        Vec3 across = velocity.subtract(radial.scale(velocity.dot(radial)));
        if (across.lengthSqr() <= 1e-12 * Math.max(1.0, velocity.lengthSqr())) {
            across = radial.cross(new Vec3(0, 1, 0));
            if (across.lengthSqr() < 1e-6) {
                across = radial.cross(new Vec3(1, 0, 0));
            }
        }
        Vec3 round = across.normalize();
        Vec3 change = round.scale(circle).subtract(velocity);
        double seconds = thrust > 0 ? change.length() / thrust : Double.POSITIVE_INFINITY;
        return new Burn(change.dot(round), change.dot(radial), change, seconds);
    }

    /**
     * About {@code points} points (2 to {@link #MOST_POINTS}) of the path of something at {@code at} going {@code velocity} round
     * {@code hole}: its Kepler conic in its own plane, one lap of an ellipse that stays in the reach, else up to where it leaves it (an
     * ellipse's or the outgoing arc of one not bound), cut where it meets the edge. Evenly spaced in the angle round the middle; a path
     * straight through the middle is a line, out to its farthest and back.
     */
    public static Path path(Hole hole, Vec3 at, Vec3 velocity, int points) {
        int n = Math.clamp(points, 2, MOST_POINTS);
        Vec3 out = at.subtract(hole.centre());
        double distance = out.length();
        double gm = hole.gm();
        if (distance > hole.reach()) {
            return new Path(List.of(at), false, true);
        }
        if (distance <= hole.edge() || distance <= 0 || gm <= 0) {
            return new Path(List.of(at), distance <= hole.edge(), false);
        }
        OrbitMath.Elements orbit = OrbitMath.elements(gm, hole.centre(), at, velocity);
        Vec3 momentum = out.cross(velocity);
        if (momentum.lengthSqr() <= STRAIGHT * gm * distance) {
            return line(hole, out.scale(1 / distance), distance, orbit, n);
        }
        double e = orbit.eccentricity();
        double p = momentum.lengthSqr() / gm;
        Vec3 normal = momentum.normalize();
        Vec3 toClosest = e > CIRCLE
                ? out.scale(velocity.lengthSqr() - gm / distance).subtract(velocity.scale(out.dot(velocity))).normalize()
                : out.scale(1 / distance);
        Vec3 ahead = normal.cross(toClosest);
        Vec3 unit = out.scale(1 / distance);
        double from = Math.atan2(unit.dot(ahead), unit.dot(toClosest));
        double to;
        boolean leaves = false;
        boolean meets = false;
        if (OrbitMath.boundWithin(orbit, hole.reach())) {
            to = from + 2 * Math.PI;
        } else {
            to = Math.max(from, crossing(p, e, hole.reach()));
            leaves = true;
        }
        if (orbit.periapsis() < hole.edge()) {
            double atEdge = crossing(p, e, hole.edge());
            double cut = from < 0 ? -atEdge : 2 * Math.PI - atEdge;
            if (cut < to) {
                to = cut;
                meets = true;
                leaves = false;
            }
        }
        List<Vec3> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double angle = from + (to - from) * i / (n - 1);
            double r = p / (1 + e * Math.cos(angle));
            list.add(hole.centre().add(toClosest.scale(r * Math.cos(angle)).add(ahead.scale(r * Math.sin(angle)))));
        }
        return new Path(List.copyOf(list), meets, leaves);
    }

    /** The angle from the closest pass, 0 to pi, at which a conic of semi-latus rectum {@code p} and eccentricity {@code e} is {@code r} out. */
    private static double crossing(double p, double e, double r) {
        return Math.acos(Math.clamp((p / r - 1) / Math.max(e, CIRCLE), -1.0, 1.0));
    }

    /** A path straight through the middle along {@code unit}: out to its farthest pass if it goes out, then in to the edge, or out of the reach. */
    private static Path line(Hole hole, Vec3 unit, double distance, OrbitMath.Elements orbit, int n) {
        double far = orbit.radialSpeed() > 0 ? Math.min(orbit.apoapsis(), hole.reach()) : distance;
        boolean leaves = far >= hole.reach();
        double up = far - distance;
        double total = up + (leaves ? 0 : far - hole.edge());
        List<Vec3> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double s = total * i / (n - 1);
            double r = s <= up ? distance + s : far - (s - up);
            list.add(hole.centre().add(unit.scale(r)));
        }
        return new Path(List.copyOf(list), !leaves, leaves);
    }

    /**
     * The path of something at {@code at} going {@code velocity} round {@code rock}: a run of its constant pull, by velocity Verlet,
     * {@link #STEPS_PER_LAP} steps to a lap of the circle at its passes' mean distance and at most {@link #MOST_STEPS}, stopping after
     * one lap round the middle, or where it meets the rock or leaves the reach.
     */
    public static Path path(Rock rock, Vec3 at, Vec3 velocity) {
        Path[] path = new Path[1];
        run(rock, at, velocity, path);
        return path[0];
    }

    /** Runs {@link #path(Rock, Vec3, Vec3)}, putting the path in {@code into} when it is given; returns a lap's seconds, or infinity. */
    private static double run(Rock rock, Vec3 at, Vec3 velocity, Path[] into) {
        Vec3 centre = rock.centre();
        double a = rock.acceleration();
        Vec3 x = at.subtract(centre);
        double distance = x.length();
        if (distance > rock.reach() || distance <= rock.radius() || a <= 0) {
            if (into != null) {
                into[0] = new Path(List.of(at), distance <= rock.radius(), distance > rock.reach());
            }
            return Double.POSITIVE_INFINITY;
        }
        double[] passes = rockPasses(a, x, velocity);
        double mean = Math.max(rock.radius(), (passes[0] + Math.min(passes[1], rock.reach())) / 2);
        double dt = 2 * Math.PI * Math.sqrt(mean / a) / STEPS_PER_LAP;
        List<Vec3> list = into == null ? null : new ArrayList<>(MOST_STEPS + 1);
        if (list != null) {
            list.add(at);
        }
        Vec3 v = velocity;
        double swept = 0;
        double lap = Double.POSITIVE_INFINITY;
        boolean meets = false;
        boolean leaves = false;
        for (int step = 1; step <= MOST_STEPS; step++) {
            v = v.add(rockPull(x, a, dt / 2));
            Vec3 next = x.add(v.scale(dt));
            v = v.add(rockPull(next, a, dt / 2));
            double r = next.length();
            if (r <= rock.radius() || r > rock.reach()) {
                meets = r <= rock.radius();
                leaves = !meets;
                if (list != null) {
                    list.add(centre.add(x.add(next.subtract(x).scale(chord(x, next, meets ? rock.radius() : rock.reach(), meets)))));
                }
                break;
            }
            double turn = Math.atan2(x.cross(next).length(), x.dot(next));
            if (swept + turn >= 2 * Math.PI) {
                lap = (step - 1 + (2 * Math.PI - swept) / turn) * dt;
                if (list != null) {
                    list.add(centre.add(next));
                }
                break;
            }
            swept += turn;
            x = next;
            if (list != null) {
                list.add(centre.add(x));
            }
        }
        if (into != null) {
            into[0] = new Path(List.copyOf(list), meets, leaves);
        }
        return lap;
    }

    /**
     * How far along the step from {@code from} to {@code to}, 0 to 1, it crosses the sphere {@code radius} round the middle: the first
     * crossing going in ({@code entering}), else the last going out.
     */
    private static double chord(Vec3 from, Vec3 to, double radius, boolean entering) {
        Vec3 step = to.subtract(from);
        double a = step.lengthSqr();
        double b = 2 * from.dot(step);
        double c = from.lengthSqr() - radius * radius;
        double root = Math.sqrt(Math.max(0, b * b - 4 * a * c));
        double share = a <= 0 ? 0 : (entering ? -b - root : -b + root) / (2 * a);
        return Math.clamp(share, 0.0, 1.0);
    }

    /** The change in speed a constant pull of {@code acceleration} toward the middle gives something {@code out} from it over {@code seconds}. */
    private static Vec3 rockPull(Vec3 out, double acceleration, double seconds) {
        double distance = out.length();
        return distance < 0.01 ? Vec3.ZERO : out.scale(-acceleration * seconds / distance);
    }
}
