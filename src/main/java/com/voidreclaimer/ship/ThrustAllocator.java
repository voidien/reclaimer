package com.voidreclaimer.ship;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Turns what the pilot asks for into a throttle per thruster. Pure and config-free so it can be unit-tested.
 *
 * <p>Everything is in the ship's own frame: {@code forward}, {@code right} and {@code up} are the Helm's axes, the
 * centre of mass is where the ship turns about. A thruster pushes along its {@code push} direction at its {@code at}
 * position, so it adds force along {@code push} and torque {@code (at - centre) x push}. The pilot asks for a force
 * direction and a torque direction (each component -1, 0 or 1 along the Helm's axes); a thruster is opened in
 * proportion to how well its own force and torque serve that, and shut if it works against either. A translation key
 * alone does not care about the torque it causes and a rotation key alone not about the force (the holds, or the
 * pilot's other hand, deal with that); when both are asked for at once only thrusters that serve both, or serve one
 * without hurting the other, open.
 */
public final class ThrustAllocator {
    /** A thruster of the ship: where it is, which way it pushes (ship frame, unit vector), and how hard it can at full throttle. */
    public record Thruster(Vector3dc at, Vector3dc push, double maxForce) {}

    /** The ship's axes in its own frame. */
    public record Frame(Vector3dc forward, Vector3dc right, Vector3dc up, Vector3dc centreOfMass) {}

    /**
     * How far a turn may open the thrusters that push along a drift ({@link #turnHold}): a thruster counts for the turn at
     * {@code 1 - cut * (its push along drift)}, and at no less than nothing, so the engine pushing straight along the drift is the first
     * held back and a jet across it keeps its whole turn. Only what the turn opens is held: a turn that shuts a thruster still shuts it.
     * {@code drift} is unit long, in the ship frame. {@link #NONE} holds nothing back.
     */
    public record TurnHold(Vector3dc drift, double cut) {
        public static final TurnHold NONE = new TurnHold(new Vector3d(), 0.0);

        /** The share (0 to 1) of what the turn asks of {@code thruster} that it may still give. */
        public double kept(Thruster thruster) {
            return cut <= 0.0 ? 1.0 : Math.max(0.0, 1.0 - cut * Math.max(0.0, thruster.push().dot(drift)));
        }
    }

    /** Any component of a thruster's contribution below this (as a fraction of the best possible) is treated as none. */
    static final double DEAD_ZONE = 0.05;
    /** A thruster with this share of the best lever for a turn, or more, counts for that turn in full; with less, by the square ({@link #leverCount}). */
    static final double LEVER_SHARE = 0.5;
    /** The most {@link TurnHold#cut} goes to: a thruster that pushes along the drift by a ten-thousandth of its push or more is then shut for the turn. */
    static final double MOST_CUT = 1.0e4;
    /** The least cut {@link #turnHold} looks at: under it a cut holds back no thruster by more than a thousandth. */
    static final double LEAST_CUT = 1.0e-3;
    /** How many times {@link #turnHold} halves the cut's range, on its logarithm: about a hundred-thousandth of the cut at the end. */
    static final int CUT_HALVINGS = 20;

    private ThrustAllocator() {}

    /** The throttles (0 to 1) for {@code thrusters}, in order, that best give the pilot's keys in {@code frame}. */
    public static double[] throttles(List<Thruster> thrusters, Frame frame, PilotInput input) {
        return throttles(thrusters, frame, PilotAxes.of(input));
    }

    /** The throttles (0 to 1) for {@code thrusters}, in order, that best give the six axes in {@code frame}: half an axis asks for half. */
    public static double[] throttles(List<Thruster> thrusters, Frame frame, PilotAxes input) {
        Vector3d force = wanted(frame, input.surge(), input.sway(), input.heave());
        // Rotation about an axis follows the right-hand rule: with the nose along forward, roll right is a torque about +forward,
        // nose up about +right, yaw left about +up.
        Vector3d torque = wanted(frame, input.roll(), input.pitch(), input.yaw());
        return throttles(thrusters, frame, force, torque);
    }

    /**
     * The throttles for a request given as vectors: a wanted force and a wanted torque in the ship frame, each of length
     * 0 to 1 (longer ones, the keys' sums, are cut to 1). The length is the gain: the holds ask for the opposite of the
     * ship's velocity and spin with a length that shrinks as the ship slows, so they ease off instead of overshooting.
     */
    public static double[] throttles(List<Thruster> thrusters, Frame frame, Vector3dc wantedForce, Vector3dc wantedTorque) {
        return throttles(thrusters, frame, wantedForce, wantedTorque, TurnHold.NONE);
    }

    /** {@link #throttles(List, Frame, Vector3dc, Vector3dc)}, with what the turn opens along a drift held back by {@code held}. */
    public static double[] throttles(List<Thruster> thrusters, Frame frame, Vector3dc wantedForce, Vector3dc wantedTorque, TurnHold held) {
        return throttles(thrusters, wantedForce, turning(thrusters, frame, wantedTorque), held);
    }

    /**
     * What a turn of {@code wantedTorque} (cut to 1 when longer) asks of each thruster, before any hold: worked out once for a turn, since
     * it depends neither on the force asked with it nor on how far the turn is held ({@link #turnHold} tries many of those in a tick).
     */
    static double[] turning(List<Thruster> thrusters, Frame frame, Vector3dc wantedTorque) {
        double[] out = new double[thrusters.size()];
        Vector3d torque = new Vector3d(wantedTorque);
        if (torque.lengthSquared() == 0.0) {
            return out;
        }
        if (torque.lengthSquared() > 1.0) {
            torque.normalize();
        }
        // Each thruster's turn about the centre of mass, for its push: as long as its lever.
        Vector3d[] turns = new Vector3d[thrusters.size()];
        for (int i = 0; i < turns.length; i++) {
            Thruster t = thrusters.get(i);
            turns[i] = new Vector3d(t.at()).sub(frame.centreOfMass()).cross(new Vector3d(t.push()));
        }
        // Each of the Helm's axes by itself: a long lever for a pitch is no measure of what a roll needs, and would shut the roll's jets
        // while both are asked.
        addTurn(out, thrusters, turns, frame.forward(), torque.dot(frame.forward()));
        addTurn(out, thrusters, turns, frame.right(), torque.dot(frame.right()));
        addTurn(out, thrusters, turns, frame.up(), torque.dot(frame.up()));
        return out;
    }

    /**
     * Adds to {@code out} what a turn of {@code asked} (-1 to 1) about {@code axis} asks of each thruster. One whose push passes close by the
     * axis turns the ship little and shoves it a lot: an engine a hair off the centre line would answer a small turn with its whole force,
     * for the dampener to fight. So a thruster is opened in full only with at least {@link #LEVER_SHARE} of the best lever there is for this
     * turn, counted about this axis alone (one of a pair of engines side by side has a long lever, but for a yaw), and for much less below
     * that ({@link #leverCount}). Shutting one that the keys opened shoves nothing, and it is what keeps a ship straight whose engines miss
     * its middle, so there its whole lever counts, in proportion.
     */
    private static void addTurn(double[] out, List<Thruster> thrusters, Vector3d[] turns, Vector3dc axis, double asked) {
        if (asked == 0.0) {
            return;
        }
        double way = Math.signum(asked);
        double bestLever = 0.0;
        for (int i = 0; i < turns.length; i++) {
            if (thrusters.get(i).maxForce() > 0.0) {
                bestLever = Math.max(bestLever, turns[i].dot(axis) * way);
            }
        }
        if (bestLever <= 0.0) {
            return;
        }
        for (int i = 0; i < turns.length; i++) {
            double lever = turns[i].length();
            if (lever > 0.0) {
                double about = turns[i].dot(axis) * way;
                double counts = about > 0.0 ? leverCount(about / bestLever) : Math.min(1.0, lever / bestLever / LEVER_SHARE);
                out[i] += about / lever * Math.abs(asked) * counts;
            }
        }
    }

    /**
     * How much of a turn a thruster with {@code share} of the best lever is opened for (0 to 1): all from {@link #LEVER_SHARE} up, and under it
     * by the square, not in proportion: the turn it gives for its push falls with its lever, and its shove does not. In proportion, main
     * engines a quarter of a block off the middle opened a sixth at a full pitch, a push the whole ship felt for a turn nobody saw (L86).
     */
    static double leverCount(double share) {
        double part = Math.min(1.0, share / LEVER_SHARE);
        return part * part;
    }

    /** The throttles for {@code wantedForce} (cut to 1 when longer) with each thruster's part of a turn as {@link #turning} gave it, held back by {@code held}. */
    static double[] throttles(List<Thruster> thrusters, Vector3dc wantedForce, double[] turning, TurnHold held) {
        double[] out = new double[thrusters.size()];
        Vector3d force = new Vector3d(wantedForce);
        if (force.lengthSquared() > 1.0) {
            force.normalize();
        }
        boolean pushes = force.lengthSquared() > 0.0;
        for (int i = 0; i < thrusters.size(); i++) {
            Thruster t = thrusters.get(i);
            double along = pushes ? t.push().dot(force) : 0.0;
            double turn = turning[i];
            if (turn > 0.0) {
                turn *= held.kept(t);
            }
            // Helping one request and hurting the other cancels out: such a thruster stays shut rather than fighting the
            // other request (the holds would otherwise open a jet that brakes drift while feeding the spin).
            double want = along + turn;
            out[i] = want > DEAD_ZONE ? Math.min(1.0, want) : 0.0;
        }
        return out;
    }

    /** The force the pilot's keys ask for, without their turn. */
    public static Vector3d keyForce(Frame frame, PilotInput input) {
        return keyForce(frame, PilotAxes.of(input));
    }

    /** The force the axes ask for, without their turn. */
    public static Vector3d keyForce(Frame frame, PilotAxes input) {
        return wanted(frame, input.surge(), input.sway(), input.heave());
    }

    /** {@code wanted}, in the ship frame, with nothing left that adds to a speed at {@code cap}: at the cap the keys still steer the ship. What the thrusters make of it is {@link #capShare}'s to check. */
    public static Vector3d underCap(Vector3dc wanted, Vector3dc velocityShipFrame, double cap) {
        return underCap(wanted, velocityShipFrame, cap, 0.0);
    }

    /** {@link #underCap(Vector3dc, Vector3dc, double)}, fading the push out over the last {@code ramp} blocks a second, so a ship eases up to the cap instead of hitting it. */
    public static Vector3d underCap(Vector3dc wanted, Vector3dc velocityShipFrame, double cap, double ramp) {
        Vector3d allowed = new Vector3d(wanted);
        double speed = velocityShipFrame.length();
        if (speed >= cap - ramp && speed > 0.0) {
            Vector3d along = new Vector3d(velocityShipFrame).div(speed);
            double adding = allowed.dot(along);
            if (adding > 0.0) {
                double kept = ramp > 0.0 ? Math.max(0.0, (cap - speed) / ramp) : 0.0;
                allowed.fma(-adding * (1.0 - kept), along);
            }
        }
        return allowed;
    }

    /** The force {@code throttles} give along {@code direction} (unit long, ship frame): each thruster's share of its push by what it can give now. */
    static double along(List<Thruster> thrusters, double[] throttles, Vector3dc direction) {
        double sum = 0.0;
        for (int i = 0; i < thrusters.size(); i++) {
            sum += throttles[i] * thrusters.get(i).maxForce() * thrusters.get(i).push().dot(direction);
        }
        return sum;
    }

    /**
     * The share (0 to 1) of the keys' push a ship near its cap keeps, so that at the cap the keys only turn its drift and never
     * lengthen it (the owner's answer of 2026-11-10). {@link #underCap} takes the lengthening part out of what the keys ask for, but
     * what the thrusters then give can still lengthen the drift: the turn needs a push against the drift, and the jets for that may be
     * dry, missing or weak beside the engines. So this looks at the force the ship would really get: with {@code keys} (already under
     * the cap) and {@code turn} through the allocator, each thruster then at least at its throttle in {@code others} (the holds and
     * the brake over the cap). At the cap and over it the keys keep the largest share at which that force pushes along the drift no
     * harder than with no keys at all; under it they keep it all ({@link #underCap} already eases them up to it).
     */
    public static double capShare(List<Thruster> thrusters, Frame frame, Vector3dc keys, Vector3dc turn, double[] others, Vector3dc velocityShipFrame,
                                  double cap) {
        return capShare(thrusters, frame, keys, turn, TurnHold.NONE, others, velocityShipFrame, cap);
    }

    /** {@link #capShare(List, Frame, Vector3dc, Vector3dc, double[], Vector3dc, double)}, with the turn held back by {@code held} ({@link #turnHold}). */
    public static double capShare(List<Thruster> thrusters, Frame frame, Vector3dc keys, Vector3dc turn, TurnHold held, double[] others,
                                  Vector3dc velocityShipFrame, double cap) {
        return capShare(thrusters, keys, turning(thrusters, frame, turn), held, others, velocityShipFrame, cap);
    }

    private static double capShare(List<Thruster> thrusters, Vector3dc keys, double[] turning, TurnHold held, double[] others, Vector3dc velocityShipFrame,
                                   double cap) {
        double speed = velocityShipFrame.length();
        if (speed <= 0.0 || speed < cap || keys.lengthSquared() == 0.0) {
            return 1.0;
        }
        Vector3d drift = new Vector3d(velocityShipFrame).div(speed);
        double none = alongWith(thrusters, keys, 0.0, turning, held, others, drift);
        double all = alongWith(thrusters, keys, 1.0, turning, held, others, drift);
        // A rounding's worth over is no lengthening: a ship with jets all round keeps its whole push across the drift.
        double limit = none + rounding(thrusters);
        if (all <= limit) {
            return 1.0;
        }
        double low = 0.0;
        double high = 1.0;
        for (int i = 0; i < 12; i++) {
            double middle = (low + high) / 2.0;
            if (alongWith(thrusters, keys, middle, turning, held, others, drift) <= limit) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private static double alongWith(List<Thruster> thrusters, Vector3dc keys, double share, double[] turning, TurnHold held, double[] others, Vector3dc drift) {
        double[] throttles = throttles(thrusters, new Vector3d(keys).mul(share), turning, held);
        for (int i = 0; i < throttles.length; i++) {
            throttles[i] = Math.max(throttles[i], others[i]);
        }
        return along(thrusters, throttles, drift);
    }

    /** A rounding's worth of force for {@code thrusters}: a push along the drift no larger than this is none. */
    private static double rounding(List<Thruster> thrusters) {
        double strongest = 0.0;
        for (Thruster t : thrusters) {
            strongest = Math.max(strongest, t.maxForce());
        }
        return 1.0e-9 * strongest;
    }

    /**
     * How far the turn is held back at the cap (the owner's answers of 2026-12-01, L87: the turn is held under the cap too, and let through
     * when nothing can brake). As with the keys ({@link #capShare}), at the cap and over it the turn may not have the thrusters push along
     * the drift harder than the keys ({@code keys}, already held to their share) and the holds and the brake in {@code holds} (force
     * requests, each through the allocator with the turn, as {@link #holding} does) push with no turn at all. Only what the turn opens along
     * the drift is held back, the thrusters most along it first and no further than needed: a turn that the jets across the drift give (the
     * RCS, or a gyroscope, which is not a thruster) stays as it is. As the keys' push does ({@link #underCap}), what the turn adds along the
     * drift fades out over the last {@code ramp} blocks a second, so a ship eases up to the cap instead of passing it by a tick's push; under
     * that nothing is held back. A ship with no working thruster against its drift ({@link #brakes}) is let turn whatever its speed: it could
     * never slow down again, and turned round its engines brake it back down to the cap.
     */
    public static TurnHold turnHold(List<Thruster> thrusters, Frame frame, Vector3dc keys, Vector3dc turn, List<? extends Vector3dc> holds,
                                    Vector3dc velocityShipFrame, double cap, double ramp) {
        return turnHold(thrusters, keys, turning(thrusters, frame, turn), holds, velocityShipFrame, cap, ramp);
    }

    private static TurnHold turnHold(List<Thruster> thrusters, Vector3dc keys, double[] turning, List<? extends Vector3dc> holds,
                                     Vector3dc velocityShipFrame, double cap, double ramp) {
        double speed = velocityShipFrame.length();
        if (speed <= 0.0 || speed < cap - ramp || isZero(turning)) {
            return TurnHold.NONE;
        }
        Vector3d drift = new Vector3d(velocityShipFrame).div(speed);
        if (!brakes(thrusters, drift)) {
            return TurnHold.NONE;
        }
        double held = pushed(thrusters, keys, new double[thrusters.size()], holds, TurnHold.NONE, drift);
        double free = pushed(thrusters, keys, turning, holds, TurnHold.NONE, drift);
        double kept = ramp > 0.0 ? Math.max(0.0, Math.min(1.0, (cap - speed) / ramp)) : 0.0;
        double limit = held + Math.max(0.0, free - held) * kept + rounding(thrusters);
        if (free <= limit) {
            return TurnHold.NONE;
        }
        if (pushed(thrusters, keys, turning, holds, new TurnHold(drift, MOST_CUT), drift) > limit) {
            return new TurnHold(drift, MOST_CUT);
        }
        // The more of the cut, the less the turn pushes along the drift: the least cut that keeps it to the limit, found on the cut's
        // logarithm, since it may lie anywhere from a thousandth to MOST_CUT.
        double low = Math.log(LEAST_CUT);
        double high = Math.log(MOST_CUT);
        for (int i = 0; i < CUT_HALVINGS; i++) {
            double middle = (low + high) / 2.0;
            if (pushed(thrusters, keys, turning, holds, new TurnHold(drift, Math.exp(middle)), drift) <= limit) {
                high = middle;
            } else {
                low = middle;
            }
        }
        return new TurnHold(drift, Math.exp(high));
    }

    /**
     * Whether any working thruster pushes against {@code drift} (unit long, ship frame) by more than {@link #DEAD_ZONE} of its push: what
     * could slow the ship. Without one, holding the turn at the cap would leave a ship flying on straight for good.
     */
    static boolean brakes(List<Thruster> thrusters, Vector3dc drift) {
        for (Thruster t : thrusters) {
            if (t.maxForce() > 0.0 && t.push().dot(drift) < -DEAD_ZONE) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@link #brakes} for a velocity in the ship frame, of any length: whether a working thruster could slow a ship drifting so, as
     * {@link #turnHold} asks before it holds a turn. A still ship has no drift to brake. Read only by {@code debug helm} (HelmTrace's cap
     * line); the flight path never calls it.
     */
    public static boolean canBrake(List<Thruster> thrusters, Vector3dc velocityShipFrame) {
        double speed = velocityShipFrame.length();
        return speed > 0.0 && brakes(thrusters, new Vector3d(velocityShipFrame).div(speed));
    }

    private static boolean isZero(double[] values) {
        for (double value : values) {
            if (value != 0.0) {
                return false;
            }
        }
        return true;
    }

    /** The force along {@code drift} with the keys and the turn, and the holds with the turn, all held back by {@code held}. */
    private static double pushed(List<Thruster> thrusters, Vector3dc keys, double[] turning, List<? extends Vector3dc> holds, TurnHold held, Vector3dc drift) {
        double[] throttles = throttles(thrusters, keys, turning, held);
        double[] others = holding(thrusters, holds, turning, held);
        for (int i = 0; i < throttles.length; i++) {
            throttles[i] = Math.max(throttles[i], others[i]);
        }
        return along(thrusters, throttles, drift);
    }

    /** The throttles the force requests in {@code holds} (the dampener's hold, the brake over the cap) open, each through the allocator with {@code turn}: each thruster at the most any of them asks. */
    public static double[] holding(List<Thruster> thrusters, Frame frame, List<? extends Vector3dc> holds, Vector3dc turn, TurnHold held) {
        return holding(thrusters, holds, turning(thrusters, frame, turn), held);
    }

    private static double[] holding(List<Thruster> thrusters, List<? extends Vector3dc> holds, double[] turning, TurnHold held) {
        double[] out = new double[thrusters.size()];
        for (Vector3dc hold : holds) {
            double[] these = throttles(thrusters, hold, turning, held);
            for (int i = 0; i < out.length; i++) {
                out[i] = Math.max(out[i], these[i]);
            }
        }
        return out;
    }

    /**
     * The throttles a Helm sets for a ship that has a cap: {@code keyForce} (the keys' force, {@link #keyForce}) eased up to the cap
     * ({@link #underCap}) and held to its share there ({@link #capShare}), {@code turn} eased up to the cap the same way ({@link #turnHold}), and the
     * holds and the brake in {@code holds} ({@link #holding}), each thruster at the most any of them asks. Ship frame.
     */
    public static double[] capped(List<Thruster> thrusters, Frame frame, Vector3dc keyForce, Vector3dc turn, List<? extends Vector3dc> holds,
                                  Vector3dc velocityShipFrame, double cap, double ramp) {
        // The turn's part for each thruster, worked out once for all the tries below.
        double[] asked = turning(thrusters, frame, turn);
        double[] still = new double[thrusters.size()];
        // At the cap the keys only turn the drift: whatever of their push the thrusters could only give as more speed is left out. First
        // against the holds alone, so the turn is then held to what the keys and the holds give together.
        Vector3d keys = underCap(keyForce, velocityShipFrame, cap, ramp);
        keys.mul(capShare(thrusters, keys, still, TurnHold.NONE, holding(thrusters, holds, still, TurnHold.NONE), velocityShipFrame, cap));
        TurnHold held = turnHold(thrusters, keys, asked, holds, velocityShipFrame, cap, ramp);
        double[] others = holding(thrusters, holds, asked, held);
        // And again with the turn as held: a turn can shut a thruster that balanced what the keys opened.
        keys.mul(capShare(thrusters, keys, asked, held, others, velocityShipFrame, cap));
        double[] throttles = throttles(thrusters, keys, asked, held);
        for (int i = 0; i < throttles.length; i++) {
            throttles[i] = Math.max(throttles[i], others[i]);
        }
        return throttles;
    }

    /** The push back down to {@code cap} for a ship over it, easing off as it gets there as a hold does, over {@code ramp} blocks a second. */
    public static Vector3d overCap(Vector3dc velocityShipFrame, double cap, double ramp) {
        double speed = velocityShipFrame.length();
        if (speed <= cap) {
            return new Vector3d();
        }
        return new Vector3d(velocityShipFrame).div(-speed).mul(Math.min(1.0, (speed - cap) / ramp));
    }

    /**
     * The change of speed that takes {@code velocityShipFrame} off, as far as {@code thrusters} could in {@code seconds} at full force:
     * each of the ship's three axes on its own, up to what pushes against the drift on it could give a ship of {@code mass}. Ship frame.
     * An axis with no working thruster against it keeps its drift: a ship can only hold the axes it has jets for.
     */
    public static Vector3d stoppable(List<Thruster> thrusters, Vector3dc velocityShipFrame, double mass, double seconds) {
        double[] drift = {velocityShipFrame.x(), velocityShipFrame.y(), velocityShipFrame.z()};
        double[] change = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            if (drift[axis] == 0.0 || mass <= 0.0) {
                continue;
            }
            double against = -Math.signum(drift[axis]);
            double force = 0.0;
            for (Thruster t : thrusters) {
                double along = axis == 0 ? t.push().x() : axis == 1 ? t.push().y() : t.push().z();
                force += t.maxForce() * Math.max(0.0, along * against);
            }
            change[axis] = against * Math.min(Math.abs(drift[axis]), force * seconds / mass);
        }
        return new Vector3d(change[0], change[1], change[2]);
    }

    /** {@code velocityShipFrame} on the axes where it is slower than {@code band}, and nothing on the others. */
    public static Vector3d slowAxes(Vector3dc velocityShipFrame, double band) {
        return new Vector3d(Math.abs(velocityShipFrame.x()) < band ? velocityShipFrame.x() : 0.0,
                Math.abs(velocityShipFrame.y()) < band ? velocityShipFrame.y() : 0.0,
                Math.abs(velocityShipFrame.z()) < band ? velocityShipFrame.z() : 0.0);
    }

    /** Which of the six pushes the ship can make at all: {forward, back, right, left, up, down} as the best force fraction. */
    public static double[] translationCoverage(List<Thruster> thrusters, Frame frame) {
        Vector3dc[] dirs = {frame.forward(), new Vector3d(frame.forward()).negate(), frame.right(), new Vector3d(frame.right()).negate(),
                frame.up(), new Vector3d(frame.up()).negate()};
        double[] out = new double[6];
        for (int d = 0; d < 6; d++) {
            for (Thruster t : thrusters) {
                out[d] = Math.max(out[d], t.push().dot(dirs[d]));
            }
        }
        return out;
    }

    /**
     * The most force the ship's thrusters give together one way, the strongest of its six ({forward, back, right, left, up, down}),
     * each at full throttle with what it has now ({@link Thruster#maxForce}): what the ship can set against a pull from any side by
     * turning that way from it. Over the ship's mass it is the acceleration the pilot's black hole row marks the point of no return by
     * ({@code HelmBlockEntity.Readout.acceleration}).
     */
    public static double strongestPush(List<Thruster> thrusters, Frame frame) {
        Vector3dc[] dirs = {frame.forward(), new Vector3d(frame.forward()).negate(), frame.right(), new Vector3d(frame.right()).negate(),
                frame.up(), new Vector3d(frame.up()).negate()};
        double strongest = 0.0;
        for (Vector3dc way : dirs) {
            double sum = 0.0;
            for (Thruster t : thrusters) {
                sum += t.maxForce() * Math.max(0.0, t.push().dot(way));
            }
            strongest = Math.max(strongest, sum);
        }
        return strongest;
    }

    /** Which of the six turns the ship can make: {roll right, roll left, nose up, nose down, yaw left, yaw right}. */
    public static double[] rotationCoverage(List<Thruster> thrusters, Frame frame) {
        Vector3dc[] axes = {frame.forward(), new Vector3d(frame.forward()).negate(), frame.right(), new Vector3d(frame.right()).negate(),
                frame.up(), new Vector3d(frame.up()).negate()};
        double[] out = new double[6];
        for (int a = 0; a < 6; a++) {
            for (Thruster t : thrusters) {
                Vector3d itsTorque = new Vector3d(t.at()).sub(frame.centreOfMass()).cross(new Vector3d(t.push()));
                if (itsTorque.lengthSquared() > 0.0) {
                    out[a] = Math.max(out[a], itsTorque.normalize().dot(axes[a]));
                }
            }
        }
        return out;
    }

    /**
     * What the holds ask for when the pilot leaves an axis alone: the opposite of the ship's velocity (the dampener) and of
     * its spin (the RCS lock), in the ship frame, but only along the axes the pilot is not using, so a key always wins over
     * the hold on its own axis. Speeds below {@code deadband} count as stopped; from there the request grows with the
     * speed up to full at {@code ramp} (blocks or radians per second), so a hold eases off as the ship comes to rest
     * rather than hammering it back and forth across the deadband. Returns {force, torque}.
     */
    public static Vector3d[] holdRequest(Frame frame, PilotInput keys, Vector3dc velocityShipFrame, Vector3dc spinShipFrame,
                                         boolean dampener, boolean rcsLock, double deadband, double ramp) {
        return holdRequest(frame, PilotAxes.of(keys), velocityShipFrame, spinShipFrame, dampener, rcsLock, deadband, ramp);
    }

    /** {@link #holdRequest(Frame, PilotInput, Vector3dc, Vector3dc, boolean, boolean, double, double)} for axes: one touched at all is the pilot's. */
    public static Vector3d[] holdRequest(Frame frame, PilotAxes keys, Vector3dc velocityShipFrame, Vector3dc spinShipFrame,
                                         boolean dampener, boolean rcsLock, double deadband, double ramp) {
        Vector3d force = new Vector3d();
        Vector3d torque = new Vector3d();
        if (dampener) {
            force.add(counter(frame.forward(), velocityShipFrame, keys.surge(), deadband, ramp))
                 .add(counter(frame.right(), velocityShipFrame, keys.sway(), deadband, ramp))
                 .add(counter(frame.up(), velocityShipFrame, keys.heave(), deadband, ramp));
        }
        if (rcsLock) {
            // Spin about an axis: the pilot's roll key owns the forward axis, pitch the right axis, yaw the up axis.
            torque.add(counter(frame.forward(), spinShipFrame, keys.roll(), deadband, ramp))
                  .add(counter(frame.right(), spinShipFrame, keys.pitch(), deadband, ramp))
                  .add(counter(frame.up(), spinShipFrame, keys.yaw(), deadband, ramp));
        }
        return new Vector3d[] {force, torque};
    }

    /** The push against {@code motion}'s component along {@code axis}, unless the pilot holds that axis or it is already still. */
    private static Vector3d counter(Vector3dc axis, Vector3dc motion, double keyHeld, double deadband, double ramp) {
        double along = motion.dot(axis);
        if (keyHeld != 0.0 || Math.abs(along) < deadband) {
            return new Vector3d();
        }
        return new Vector3d(axis).mul(-Math.max(-1.0, Math.min(1.0, along / ramp)));
    }

    private static Vector3d wanted(Frame frame, double forward, double right, double up) {
        return new Vector3d(frame.forward()).mul(forward).add(new Vector3d(frame.right()).mul(right)).add(new Vector3d(frame.up()).mul(up));
    }

    /** Helper for tests and the Helm: a unit vector. */
    public static Vector3d unit(double x, double y, double z) {
        return new Vector3d(x, y, z).normalize();
    }

    public static List<Thruster> none() {
        return new ArrayList<>();
    }
}
