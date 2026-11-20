package com.voidreclaimer.ship.motion;

import javax.annotation.Nullable;
import org.joml.Matrix3d;
import org.joml.Matrix3dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The rules of one stop in the sweep of fast ships ({@link ShipSweeper}): two ships, or a ship and the world's blocks, touching and still
 * closing at the start of a physics step. Pure, so they are tested alone, fuzzed over many chains of ships between walls
 * ({@code ShipStopsTest}).
 *
 * <p>A dead stop takes off what drives the two together along the way in, shared by their masses; a bounce makes them part. A ship stopped
 * against the world's blocks is held against them for the rest of the step, along the way it went in ({@link Body#heldInto}). One ship
 * <em>presses</em> a held one when its wall stands behind that one in the meeting, within 60 degrees ({@link #PRESSING}), and the pressing
 * ship goes toward that wall. Then:
 * <ul>
 *   <li>A ship pressing a held one meets it as the wall, along the wall's way only: it takes the whole of that part of the stop, and the
 *   held one, squeezed, first loses any speed away from its wall (its bounce). Whatever slides along the wall is left for a stop shared by
 *   mass, at the next look. So a ship pushed into a wall stays there, the one pushing it stops too, and nothing gains speed between a ship
 *   and a wall, at any angle. The pressing ship is held too, along that wall's way.</li>
 *   <li>Two held ships each pressing the other: squeezed between two walls, both lose their speed away from their walls, and what still
 *   closes is a dead stop shared by mass.</li>
 *   <li>A ship meets a wall it is already held against, or a ship it already met, again in the same step, in a dead stop: within one step
 *   it can only be back because something sent it back, and a bounce would rattle it between them.</li>
 *   <li>Any other meeting, a held ship met side-on along its wall say, is shared by mass like any other.</li>
 * </ul>
 * Two ships stopped dead against each other a second time in a step, or squeezed between two walls, move together for the rest of the
 * step, as one body of both masses at their common speed, momentum kept: every later stop of either moves both. And a group never goes back into a wall it was stopped against this step: in a
 * crease it slides along it, in a corner it stops ({@link #confine}). A ship between two others closing on it then settles at once, where shared a pair at a time it lost only its own
 * small share each pass.
 * Fuzzed: energy never grows, and the sweep's passes always settle.
 */
public final class ShipStops {
    /** The cosine within which a held ship's wall stands behind it, against the way the other ship comes: 60 degrees. */
    public static final double PRESSING = 0.5;
    /** Closing slower than this, in blocks a second, is not closing: what a stop leaves is rounding. */
    public static final double NOT_CLOSING = 1.0E-6;
    /**
     * A stop closing slower than this, in blocks a second, is still made, but asks for no further pass: what is left is far too slow to pass
     * through anything (Sable's own contacts hold anything under about 33 a second), and a ship wedged in a narrow crease between two walls
     * would otherwise take many passes to creep to a stop.
     */
    public static final double SETTLED = 0.5;

    private ShipStops() {}

    /** A ship in a stop: its mass, its speed, and the way into the wall it is held against this step, or null. */
    public static class Body {
        public final double mass;
        public final Vector3d velocity;
        @Nullable public Vector3d heldInto;
        /** The ships it has met this step: a second meeting is a dead stop. */
        final java.util.Set<Body> met = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        /** The group it moves with this step, joined by dead stops: itself until then; at the group's first, its members and their mass. */
        private Body root = this;
        private final java.util.List<Body> members = new java.util.ArrayList<>(java.util.List.of(this));
        private double groupMass;
        /** At the group's first: the ways into every wall the group has been stopped against this step, its members' and those behind them. */
        private final java.util.List<Vector3d> walls = new java.util.ArrayList<>();

        public Body(double mass, Vector3d velocity) {
            this.mass = mass;
            this.velocity = velocity;
            this.groupMass = mass;
        }

        /** Adds {@code change} to its speed. A ship in the game also tells Sable. */
        public void push(Vector3dc change) {
            velocity.add(change);
        }

        /** The first of the group it moves with this step. */
        Body group() {
            Body at = this;
            while (at.root != at) {
                at = at.root;
            }
            root = at;
            return at;
        }

        /** The mass of all it moves with this step. */
        public double groupMass() {
            return group().groupMass;
        }

        /** How many ships it moves with this step, itself included. */
        public int groupSize() {
            return group().members.size();
        }

        /** The ships it moves with this step, itself included. */
        public java.util.List<Body> groupMembers() {
            return java.util.Collections.unmodifiableList(group().members);
        }
    }

    /** Adds {@code change} to the speed of every ship {@code body} moves with: they stay together. */
    static void pushGroup(Body body, Vector3dc change) {
        for (Body member : body.group().members) {
            member.push(change);
        }
    }

    /**
     * {@code a} and {@code b} move together for the rest of the step, after a dead stop: every ship of both groups takes their common
     * speed, their momentum kept, as one body. Energy is only lost: what slid along where they touch stops too.
     */
    static void join(Body a, Body b) {
        Body first = a.group();
        Body second = b.group();
        if (first == second) {
            return;
        }
        second.root = first;
        first.members.addAll(second.members);
        first.groupMass += second.groupMass;
        first.walls.addAll(second.walls);
        Vector3d common = new Vector3d();
        for (Body member : first.members) {
            common.add(new Vector3d(member.velocity).mul(member.mass));
        }
        common.div(first.groupMass);
        for (Body member : first.members) {
            member.push(new Vector3d(common).sub(member.velocity));
        }
        confine(first);
    }

    /**
     * Takes off whatever drives {@code body}'s group into a wall it was stopped against this step: in a crease between two walls it slides
     * along the crease, in a corner of three it stops. Only ever takes speed off. Without it a ship wedged in a narrow crease crept to a stop
     * over many passes, each wall's stop pushing it into the other.
     */
    static void confine(Body body) {
        Body group = body.group();
        if (group.walls.isEmpty()) {
            return;
        }
        Vector3d velocity = new Vector3d(group.members.get(0).velocity);
        java.util.List<Vector3d> active = new java.util.ArrayList<>();
        Vector3d out = velocity;
        for (int tries = 0; tries < 3; tries++) {
            Vector3d worst = null;
            double most = NOT_CLOSING;
            for (Vector3d wall : group.walls) {
                double into = out.dot(wall);
                if (into > most) {
                    most = into;
                    worst = wall;
                }
            }
            if (worst == null) {
                break;
            }
            active.add(worst);
            out = alongAll(velocity, active);
        }
        if (out.dot(out) < velocity.dot(velocity) && out.distanceSquared(velocity) > NOT_CLOSING * NOT_CLOSING) {
            pushGroup(group, new Vector3d(out).sub(velocity));
        }
    }

    /** {@code velocity} with every part across the walls in {@code walls} taken off: along all of them at once. */
    private static Vector3d alongAll(Vector3dc velocity, java.util.List<Vector3d> walls) {
        java.util.List<Vector3d> basis = new java.util.ArrayList<>();
        for (Vector3d wall : walls) {
            Vector3d across = new Vector3d(wall);
            for (Vector3d known : basis) {
                across.sub(new Vector3d(known).mul(across.dot(known)));
            }
            if (across.length() > 1.0E-6) {
                basis.add(across.normalize());
            }
        }
        if (basis.size() >= 3) {
            return new Vector3d();
        }
        Vector3d along = new Vector3d(velocity);
        for (Vector3d known : basis) {
            along.sub(new Vector3d(known).mul(along.dot(known)));
        }
        return along;
    }

    /** How fast {@code hitter} closes on {@code hit} (null: the world's blocks) along {@code way}: the caller knows where they touch and how they turn. */
    @FunctionalInterface
    public interface Closing {
        double along(Body hitter, @Nullable Body hit, Vector3dc way);
    }

    /**
     * One stop worked out: which ship hits which (the hit may be the one that was moving: what presses a backed ship hits it), along which
     * way, how fast they close along it, and what stands behind each; then the addon's share and bounce, which the caller may set before
     * {@link #apply}. Neither fixed nor a sandwich, it is shared by mass, as the addon may change it.
     */
    public static final class Stop {
        public final Body hitter;
        @Nullable public final Body hit;
        public final Vector3d way;
        public final double closing;
        /** What is hit stands for the wall: the world's blocks, or a backed ship the hitter presses toward its wall. */
        public final boolean fixed;
        /** Each presses the other toward a wall behind it: a dead stop shared by mass, not asked. */
        public final boolean sandwich;
        /** The hitter meets a wall, or a ship, it already met this step: a dead stop. */
        public final boolean again;
        /** What was taken off the hit ship first, squeezed against its wall: its speed away from it. */
        public final double squeezed;
        /** The hitter's share of the stop, 0 to 1: the other's mass over both (each with what it moves with), or 1 against what stands for the wall. */
        public double share;
        public double bounce;

        Stop(Body hitter, @Nullable Body hit, Vector3d way, double closing, boolean fixed, boolean sandwich, double squeezed) {
            this.hitter = hitter;
            this.hit = hit;
            this.way = way;
            this.closing = closing;
            this.fixed = fixed;
            this.sandwich = sandwich;
            this.again = hit == null || fixed ? hitter.heldInto != null && way.dot(hitter.heldInto) >= PRESSING : hitter.met.contains(hit);
            this.squeezed = squeezed;
            this.share = fixed ? 1.0 : hit.groupMass() / (hitter.groupMass() + hit.groupMass());
        }

        /** Whether there is anything to stop: a squeeze alone can leave them no longer closing. */
        public boolean closes() {
            return closing > NOT_CLOSING;
        }


        /** Whether an addon may set its share: not against what stands for the wall. */
        public boolean shareable() {
            return !fixed && !sandwich;
        }

        /** Whether an addon may give it a bounce: not between two walls, nor against a wall met again. */
        public boolean bounceable() {
            return !sandwich && !again;
        }

        /** Whether an addon is asked about it: a dead stop between walls is part of the hit that made it. */
        public boolean asked() {
            return closes() && bounceable();
        }
    }

    /**
     * The stop of {@code moving} touching {@code other} (null: the world's blocks) and closing on it along {@code into}, the way from it
     * into the other. A backed ship squeezed loses its speed away from its wall here, already. Null if they don't close, before or after.
     */
    @Nullable
    public static Stop plan(Body moving, @Nullable Body other, Vector3dc into, Closing closing) {
        Vector3d way = new Vector3d(into);
        if (other == null) {
            double rate = closing.along(moving, null, way);
            return rate > NOT_CLOSING ? new Stop(moving, null, way, rate, true, false, 0.0) : null;
        }
        boolean movingPresses = backed(other, way) && moving.velocity.dot(other.heldInto) > NOT_CLOSING;
        boolean otherPresses = backed(moving, new Vector3d(into).negate()) && other.velocity.dot(moving.heldInto) > NOT_CLOSING;
        if (movingPresses && otherPresses) {
            double squeezed = squeeze(moving) + squeeze(other);
            double rate = closing.along(moving, other, way);
            return rate > NOT_CLOSING || squeezed > 0.0 ? new Stop(moving, other, way, rate, false, true, squeezed) : null;
        }
        // The other presses the moving one toward its wall: the other is hitting it. Nothing left to stop along the wall, what still
        // closes along where they touch is shared.
        Stop pressed = movingPresses ? fixed(moving, other, closing) : otherPresses ? fixed(other, moving, closing) : null;
        if (pressed != null) {
            return pressed;
        }
        double rate = closing.along(moving, other, way);
        return rate > NOT_CLOSING ? new Stop(moving, other, way, rate, false, false, 0.0) : null;
    }

    /**
     * The turn stop (the owner, 2026-11-17, n1116z-i113-turn-stop): what to add to a ship's {@code spin} so the point of it at {@code arm}
     * from its centre of mass, touching a wall, no longer closes on it along {@code way} (unit long, from the ship into the wall) by its
     * turn, when its turn alone drives that point in at {@code closing} blocks a second (its spin crossed with the arm, along the way).
     * A dead stop, with no bounce, of only the part of the spin that does it, so the ship keeps every turn that leaves the wall or slides
     * along it, and its turning energy never grows. Nothing when it doesn't close, or when the arm points along the way, where no turn
     * closes.
     *
     * <p>The smallest change of spin that does it, unless that adds turning energy by {@code inverseInertia} (about the world's axes; null
     * for a ship that turns alike every way): spin taken off a long ship's easy axis and put on a heavy one would, and a deck rolling onto a
     * floor would rock end to end harder than it touched (the review of 2026-11-17). Then the change a push on that point makes, weighed by
     * the inertia, which never adds energy. Not that one always: a thin beam turns about its length for almost nothing, and the one point
     * the sweep takes for a face's touch, a little off its middle, would set it rolling in place of stopping its turn.
     */
    public static Vector3d turnStop(Vector3dc spin, Vector3dc arm, Vector3dc way, double closing, @Nullable Matrix3dc inverseInertia) {
        return turnStopBy(spin, arm, way, closing, inverseInertia).change();
    }

    /** What {@link #turnStopBy} did: the change of spin, and whether it is the push's change, weighed by the inertia, in place of the smallest one. */
    public record TurnStop(Vector3d change, boolean weighed) {}

    /** {@link #turnStop}, and which of its two changes it took (n1117a-sweep-branch: {@code debug sweep} says). */
    public static TurnStop turnStopBy(Vector3dc spin, Vector3dc arm, Vector3dc way, double closing, @Nullable Matrix3dc inverseInertia) {
        // The spin's closing at the point is (spin x arm) . way = spin . (arm x way): taking closing / |u|^2 times u = arm x way off the
        // spin takes exactly that much off, the smallest change of spin that does.
        Vector3d u = new Vector3d(arm).cross(way);
        double lengthSquared = u.lengthSquared();
        if (closing <= NOT_CLOSING || lengthSquared < 1.0E-12) {
            return new TurnStop(new Vector3d(), false);
        }
        double own = spin.dot(u);
        // Never more than the turn's own closing: what the middles' stop already took off is not taken twice.
        double taken = Math.min(closing, Math.max(0.0, own));
        Vector3d smallest = new Vector3d(u).mul(-taken / lengthSquared);
        if (inverseInertia == null || taken <= 0.0) {
            return new TurnStop(smallest, false);
        }
        Matrix3d inertia = new Matrix3d(inverseInertia);
        double determinant = inertia.determinant();
        if (!(Math.abs(determinant) > 0.0) || !Double.isFinite(determinant)) {
            return new TurnStop(smallest, false);
        }
        inertia.invert();
        // Energy twice over: (spin + change) I (spin + change) - spin I spin = change I (2 spin + change).
        Vector3d twice = new Vector3d(spin).mul(2.0).add(smallest);
        if (smallest.dot(inertia.transform(twice, new Vector3d())) <= 0.0) {
            return new TurnStop(smallest, false);
        }
        // A push p on the point along the way out turns the ship by -p M u, M the inverse inertia, which takes p (u . M u) off the closing
        // and changes the energy by p (p (u . M u) / 2 - spin . u): never up while p (u . M u) is at most the turn's own closing.
        Vector3d weighed = inverseInertia.transform(u, new Vector3d());
        double weight = u.dot(weighed);
        return weight > 0.0 && Double.isFinite(weight) ? new TurnStop(weighed.mul(-taken / weight), true) : new TurnStop(new Vector3d(), false);
    }

    /**
     * A ship's turning energy, half its spin through its inertia (about the world's axes, from {@code inverseInertia}), in Sable's mass units;
     * NaN for a ship with none, or one that cannot be inverted: with no mass tracker every axis turns alike and there is no number to give.
     */
    public static double turnEnergy(Vector3dc spin, @Nullable Matrix3dc inverseInertia) {
        if (inverseInertia == null) {
            return Double.NaN;
        }
        Matrix3d inertia = new Matrix3d(inverseInertia);
        double determinant = inertia.determinant();
        if (!(Math.abs(determinant) > 0.0) || !Double.isFinite(determinant)) {
            return Double.NaN;
        }
        return 0.5 * spin.dot(inertia.invert().transform(spin, new Vector3d()));
    }

    /** Takes off what takes the held {@code body} away from its wall; how much. */
    private static double squeeze(Body body) {
        double leaving = Math.max(0.0, -body.velocity.dot(body.heldInto));
        if (leaving > 0.0) {
            pushGroup(body, new Vector3d(body.heldInto).mul(leaving));
        }
        return leaving;
    }

    /** Whether {@code body} is held with its wall within {@link #PRESSING} of {@code toward}. */
    static boolean backed(Body body, Vector3dc toward) {
        return body.heldInto != null && toward.dot(body.heldInto) >= PRESSING;
    }

    /** {@code hitter} presses the held {@code hit} toward its wall: along the wall's way only, the squeeze first. */
    @Nullable
    private static Stop fixed(Body hitter, Body hit, Closing closing) {
        Vector3d wall = new Vector3d(hit.heldInto);
        double leaving = squeeze(hit);
        double rate = closing.along(hitter, hit, wall);
        if (rate <= NOT_CLOSING && leaving == 0.0) {
            return null;
        }
        return new Stop(hitter, hit, wall, rate, true, false, leaving);
    }

    /**
     * Takes {@code stop} off: what drives them together along its way goes, times one and the bounce, shared as it says. Against the world,
     * or what stands for the wall, the hitter is held from then on along the stop's way. Returns the most any ship's speed changed, its
     * squeeze, joining and confining included, in blocks a second: past {@link #SETTLED} the sweep should look again.
     */
    public static double apply(Stop stop) {
        java.util.List<Body> touched = new java.util.ArrayList<>(stop.hitter.group().members);
        if (stop.hit != null && stop.hit.group() != stop.hitter.group()) {
            touched.addAll(stop.hit.group().members);
        }
        java.util.List<Vector3d> before = touched.stream().map(body -> new Vector3d(body.velocity)).toList();
        if (stop.closes()) {
            take(stop);
        }
        // A squeeze alone can send a ship into another wall it met: confined after every stop.
        confine(stop.hitter);
        if (stop.hit != null) {
            confine(stop.hit);
        }
        double most = stop.squeezed;
        for (int i = 0; i < touched.size(); i++) {
            most = Math.max(most, touched.get(i).velocity.distance(before.get(i)));
        }
        return most;
    }

    private static void take(Stop stop) {
        double bounce = stop.bounceable() ? Math.max(0.0, Math.min(1.0, stop.bounce)) : 0.0;
        double share = stop.shareable() ? Math.max(0.0, Math.min(1.0, stop.share)) : stop.fixed ? 1.0
                : stop.hit.groupMass() / (stop.hitter.groupMass() + stop.hit.groupMass());
        double taken = stop.closing * (1.0 + bounce);
        pushGroup(stop.hitter, new Vector3d(stop.way).mul(-taken * share));
        if (stop.hit != null && share < 1.0) {
            pushGroup(stop.hit, new Vector3d(stop.way).mul(taken * (1.0 - share)));
        }
        if (stop.fixed && stop.hitter.heldInto == null) {
            stop.hitter.heldInto = new Vector3d(stop.way);
        }
        if (stop.fixed) {
            // Against the world, or a ship held against its wall: the hitter's group may not go into that wall again this step.
            stop.hitter.group().walls.add(new Vector3d(stop.way));
        }
        if (stop.hit != null) {
            stop.hitter.met.add(stop.hit);
            stop.hit.met.add(stop.hitter);
            // Squeezed: stopped dead against each other a second time this step, or between two walls. They move together from here on,
            // so a ship between two others can't rattle; a graze, once, never glues them.
            if (bounce == 0.0 && !stop.fixed && (stop.again || stop.sandwich)) {
                join(stop.hitter, stop.hit);
            }
        }
    }
}
