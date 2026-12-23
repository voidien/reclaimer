package com.voidreclaimer.ship;

import java.util.List;
import org.joml.Matrix3dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Steers a ship with the mouse: turns what the pilot does into a wanted torque for {@link ThrustAllocator}. Pure and config-free so
 * it can be unit-tested, and it knows nothing of the Helm, which ticks it.
 *
 * <p>Two ways of steering share this interface, so they can be compared on the same ship. {@link Direct} is Space Engineers' way:
 * moving the mouse asks for a turn at that speed, and a still mouse asks the ship to stop. {@link Aimed} swings the nose toward
 * where the pilot looks. Both work through the ship's real spin, so both have inertia.
 *
 * <p>Everything is in the ship's own frame. Rotation follows the right-hand rule, as {@code lever x push} does in
 * {@link ThrustAllocator}: spin about {@code right} raises the nose, about {@code up} turns it left, about {@code forward} rolls
 * right. The torque returned has one part per axis, each -1 to 1 of what the thrusters can do, and a key held on an axis beats the
 * mouse on it. It covers stopping as well, so it replaces the RCS lock's torque rather than adding to it.
 */
public interface AimController {
    /** Seconds between two requests: the server's tick. A turn must be stopped by requests this far apart. */
    double TICK_SECONDS = 1.0 / 20.0;

    /** The wanted torque for this tick, in the ship frame. */
    Vector3d torque(ThrustAllocator.Frame frame, Request request);

    /**
     * What the pilot and the ship are doing.
     *
     * @param keys       the six axes: the pilot's keys, each -1, 0 or 1, or a script's, anywhere between
     * @param mouseRight degrees the view moved right this tick, for {@link Direct}
     * @param mouseUp    degrees the view moved up this tick, for {@link Direct}
     * @param look       where the pilot looks, a unit vector in the ship frame, for {@link Aimed}
     * @param spin       the ship's spin in the ship frame, radians per second
     * @param holdRoll   whether a roll with no key held is stopped: the RCS lock
     * @param authority  what the thrusters can do
     * @param keyRate    the fastest a held key spins the ship, radians per second: nothing else in space would stop it
     * @param level      where the ship's up should point, a unit vector in the ship frame, for {@link Aimed}: it rolls the ship there.
     *                   Null asks nothing of the roll, as a pilot's look does not
     */
    record Request(PilotAxes keys, double mouseRight, double mouseUp, Vector3dc look, Vector3dc spin, boolean holdRoll, Authority authority, double keyRate,
                   @javax.annotation.Nullable Vector3dc level) {
        public Request(PilotAxes keys, double mouseRight, double mouseUp, Vector3dc look, Vector3dc spin, boolean holdRoll, Authority authority, double keyRate) {
            this(keys, mouseRight, mouseUp, look, spin, holdRoll, authority, keyRate, null);
        }

        public Request(PilotInput keys, double mouseRight, double mouseUp, Vector3dc look, Vector3dc spin, boolean holdRoll, Authority authority, double keyRate) {
            this(PilotAxes.of(keys), mouseRight, mouseUp, look, spin, holdRoll, authority, keyRate, null);
        }

        public Request(PilotInput keys, double mouseRight, double mouseUp, Vector3dc look, Vector3dc spin, boolean holdRoll, Authority authority) {
            this(PilotAxes.of(keys), mouseRight, mouseUp, look, spin, holdRoll, authority, Double.POSITIVE_INFINITY, null);
        }
    }

    /**
     * How fast the thrusters can change the spin about one axis, in radians per second squared: {@code plus} by the right-hand rule,
     * {@code minus} the other way. A ship that lost jets, or was built with none on one side, has less of one or none. {@code stops} is
     * whether a spin is stopped with no key held: not where that would cost the ship more than it mends ({@link Authority#mends}).
     */
    record Ways(double plus, double minus, boolean stops, double restPlus, double restMinus) {
        /** The share of a turn under which it is given outright, where every jet turns the ship squarely about the axis: twice what opens them. */
        private static final double SQUARE = 2.0 * ThrustAllocator.DEAD_ZONE;

        Ways(double plus, double minus) {
            this(plus, minus, true, SQUARE, SQUARE);
        }

        /** The slowest change of spin of this sign, in a tick, that is left to the jets: a slower one may open none of them. */
        double least(double change) {
            return (change >= 0.0 ? restPlus * plus : restMinus * minus) * TICK_SECONDS;
        }

        /** The weaker way round: that is what has to stop a turn, whichever way it goes, so a turn asked for goes by it. */
        double weaker() {
            return Math.min(plus, minus);
        }

        /** The way that gives a change of spin of this sign. */
        double toward(double change) {
            return change >= 0.0 ? plus : minus;
        }
    }

    /** How fast the thrusters can change the ship's spin about each of its axes, each way round. */
    record Authority(Ways aboutRight, Ways aboutUp, Ways aboutForward) {
        /** As fast both ways round. */
        public Authority(double pitch, double yaw, double roll) {
            this(new Ways(pitch, pitch), new Ways(yaw, yaw), new Ways(roll, roll));
        }

        /** The pitch the ship can also stop: the weaker way round. */
        public double pitch() {
            return aboutRight.weaker();
        }

        /** The yaw the ship can also stop: the weaker way round. */
        public double yaw() {
            return aboutUp.weaker();
        }

        /** The roll the ship can also stop: the weaker way round. */
        public double roll() {
            return aboutForward.weaker();
        }

        /**
         * The axes the thrusters turn the ship about one way only, with how fast (degrees per second squared) and whether a spin the other
         * way is stopped with no key held, for {@code debug helm}; empty for a ship that turns both ways about every axis it turns about.
         */
        public List<String> oneWays() {
            List<String> found = new java.util.ArrayList<>();
            oneWay(found, "pitch", aboutRight, "up", "down");
            oneWay(found, "yaw", aboutUp, "left", "right");
            oneWay(found, "roll", aboutForward, "right", "left");
            return found;
        }

        private static void oneWay(List<String> found, String axis, Ways ways, String plus, String minus) {
            if (ways.plus() > 0.0 != ways.minus() > 0.0) {
                found.add(String.format(java.util.Locale.ROOT, "%s %.0f, %s only (%s)", axis, Math.toDegrees(Math.max(ways.plus(), ways.minus())),
                        ways.plus() > 0.0 ? plus : minus, ways.stops() ? "stops a spin the other way" : "shut with no key held"));
            }
        }

        /** {@code inverseInertia} is in the ship frame, about the centre of mass. */
        public static Authority of(List<ThrustAllocator.Thruster> thrusters, ThrustAllocator.Frame frame, Matrix3dc inverseInertia) {
            return of(thrusters, frame, inverseInertia, 0.0);
        }

        /** {@code freeTurn} is how fast the ship's spin can change on any axis without its thrusters, radians per second squared. */
        public static Authority of(List<ThrustAllocator.Thruster> thrusters, ThrustAllocator.Frame frame, Matrix3dc inverseInertia, double freeTurn) {
            return new Authority(about(frame.right(), thrusters, frame, inverseInertia, freeTurn), about(frame.up(), thrusters, frame, inverseInertia, freeTurn),
                    about(frame.forward(), thrusters, frame, inverseInertia, freeTurn));
        }

        /**
         * What to take off {@code spin} outright (ship frame, radians per second) while a turn is held still: each axis turning so slowly
         * that stopping it asks the readiest jet for less than twice {@link ThrustAllocator#DEAD_ZONE} of its throttle. Under the dead zone
         * they stay shut, and the ship turned on for good, up to two degrees a second on a long one whose jets sit at its corners. Never more
         * than the jets could give in a tick, so a ship whose jets can't stop it (none that way, or dry) keeps its spin.
         */
        public Vector3d restSpin(Vector3dc spin, ThrustAllocator.Frame frame) {
            Vector3d change = new Vector3d();
            rest(change, frame.right(), spin, aboutRight);
            rest(change, frame.up(), spin, aboutUp);
            rest(change, frame.forward(), spin, aboutForward);
            return change;
        }

        /** {@link #restSpin} of the roll alone, for a ship whose nose is being steered. */
        public Vector3d restRoll(Vector3dc spin, ThrustAllocator.Frame frame) {
            Vector3d change = new Vector3d();
            rest(change, frame.forward(), spin, aboutForward);
            return change;
        }

        private static void rest(Vector3d change, Vector3dc axis, Vector3dc spin, Ways ways) {
            double rate = spin.dot(axis);
            if (rate != 0.0 && ways.stops() && Math.abs(rate) <= ways.least(-rate)) {
                change.fma(-rate, axis);
            }
        }

        private static Ways about(Vector3dc axis, List<ThrustAllocator.Thruster> thrusters, ThrustAllocator.Frame frame, Matrix3dc inverseInertia, double freeTurn) {
            double perTorque = inverseInertia.transform(new Vector3d(axis)).dot(axis);
            Vector3d back = new Vector3d(axis).negate();
            double plus = torqueAbout(axis, thrusters, frame) * perTorque + freeTurn;
            double minus = torqueAbout(back, thrusters, frame) * perTorque + freeTurn;
            boolean oneWay = plus > 0.0 != minus > 0.0;
            return new Ways(plus, minus, !oneWay || mends(plus > 0.0 ? axis : back, thrusters, frame, inverseInertia),
                    restShare(axis, thrusters, frame), restShare(back, thrusters, frame));
        }

        /**
         * The share of a turn along {@code way} under which it is given outright: twice what opens the readiest jet. A jet at a long hull's
         * corner turns it mostly end over end, so a roll asks it for a small part of its throttle, and it opens late.
         */
        private static double restShare(Vector3dc way, List<ThrustAllocator.Thruster> thrusters, ThrustAllocator.Frame frame) {
            double readiest = 0.0;
            double[] asked = ThrustAllocator.turning(thrusters, frame, way);
            for (int i = 0; i < asked.length; i++) {
                readiest = Math.max(readiest, thrusters.get(i).maxForce() > 0.0 ? asked[i] : 0.0);
            }
            return readiest > 0.0 ? Math.min(1.0, Ways.SQUARE / readiest) : Ways.SQUARE;
        }

        /**
         * Whether turning along {@code way}, the only way round the jets can, leaves the ship better off: the push that comes with it can
         * be braked, and it gives the other axes less spin than it takes off this one. An engine a hair off the centre line, alone, would
         * send the ship away for good to stop a small spin, and set it turning about the other axes, which nothing takes off again.
         */
        private static boolean mends(Vector3dc way, List<ThrustAllocator.Thruster> thrusters, ThrustAllocator.Frame frame, Matrix3dc inverseInertia) {
            double[] throttles = ThrustAllocator.throttles(thrusters, frame, new Vector3d(), way);
            Vector3d push = new Vector3d();
            Vector3d torque = new Vector3d();
            double opened = 0.0;
            for (int i = 0; i < throttles.length; i++) {
                ThrustAllocator.Thruster thruster = thrusters.get(i);
                Vector3d force = new Vector3d(thruster.push()).mul(throttles[i] * thruster.maxForce());
                push.add(force);
                torque.add(new Vector3d(thruster.at()).sub(frame.centreOfMass()).cross(force));
                opened += force.length();
            }
            Vector3d change = inverseInertia.transform(torque);
            double along = change.dot(way);
            if (change.fma(-along, way).length() >= along) {
                return false;
            }
            // Jets that balance each other leave a rounding's worth of push.
            return push.length() <= 1.0E-6 * opened || ThrustAllocator.brakes(thrusters, push.normalize());
        }

        /** The torque the allocator really gets along {@code axis} when asked for all of it: it opens each jet only as far as it helps. */
        private static double torqueAbout(Vector3dc axis, List<ThrustAllocator.Thruster> thrusters, ThrustAllocator.Frame frame) {
            double[] throttles = ThrustAllocator.throttles(thrusters, frame, new Vector3d(), axis);
            double total = 0.0;
            for (int i = 0; i < throttles.length; i++) {
                ThrustAllocator.Thruster thruster = thrusters.get(i);
                Vector3d lever = new Vector3d(thruster.at()).sub(frame.centreOfMass());
                total += throttles[i] * thruster.maxForce() * lever.cross(thruster.push(), new Vector3d()).dot(axis);
            }
            return total;
        }
    }

    /**
     * Moving the mouse asks for a turn at that speed, and a still mouse asks the ship to stop, so the ship stops by itself.
     *
     * @param sensitivity how much of the view's speed the ship is asked for
     * @param maxRate     the fastest turn asked for, radians per second
     * @param stopSeconds the longest a turn may take to stop: a ship with weak thrusters for its size turns no faster than that allows
     */
    record Direct(double sensitivity, double maxRate, double stopSeconds) implements AimController {
        public static final Direct DEFAULT = new Direct(1.0, Math.toRadians(90.0), 2.0);

        @Override
        public Vector3d torque(ThrustAllocator.Frame frame, Request request) {
            return steer(frame, request, rate(request.mouseUp(), request.authority().pitch()), rate(-request.mouseRight(), request.authority().yaw()), null);
        }

        private double rate(double degreesThisTick, double authority) {
            double limit = Math.min(maxRate, authority * stopSeconds);
            return Math.max(-limit, Math.min(limit, Math.toRadians(degreesThisTick) / TICK_SECONDS * sensitivity));
        }
    }

    /**
     * Swings the nose toward where the pilot looks. It turns no faster than it can stop by the time it gets there, and eases over
     * the last of the way instead of snapping onto the target.
     *
     * @param maxRate the fastest turn asked for, radians per second
     * @param settle  turning speed per radian still to go, per second: the ease near the target
     */
    record Aimed(double maxRate, double settle) implements AimController {
        public static final Aimed DEFAULT = new Aimed(Math.toRadians(90.0), 3.0);

        @Override
        public Vector3d torque(ThrustAllocator.Frame frame, Request request) {
            Vector3d turn = turnToward(frame, request.look());
            Double rollRight = request.level() == null ? null : rate(rollToward(frame, request.level()), request.authority().roll());
            return steer(frame, request, rate(turn.dot(frame.right()), request.authority().pitch()), rate(turn.dot(frame.up()), request.authority().yaw()), rollRight);
        }

        /**
         * The roll about {@code forward}, in radians, that takes {@code up} onto {@code level} as far as a roll can: only the part of
         * {@code level} across the nose counts. Nothing when it lies along the nose.
         */
        static double rollToward(ThrustAllocator.Frame frame, Vector3dc level) {
            double sine = frame.up().cross(level, new Vector3d()).dot(frame.forward());
            double cosine = frame.up().dot(level);
            return Math.abs(sine) < 1.0E-9 && Math.abs(cosine) < 1.0E-9 ? 0.0 : Math.atan2(sine, cosine);
        }

        private double rate(double radians, double authority) {
            double left = Math.abs(radians);
            return Math.copySign(Math.min(Math.min(maxRate, settle * left), stoppableRate(left, authority)), radians);
        }

        /** The rotation that takes {@code forward} onto {@code look}: its axis, as long as its angle in radians. */
        private static Vector3d turnToward(ThrustAllocator.Frame frame, Vector3dc look) {
            Vector3d axis = frame.forward().cross(look, new Vector3d());
            double sine = axis.length();
            double angle = Math.atan2(sine, frame.forward().dot(look));
            if (sine > 1.0E-9) {
                return axis.mul(angle / sine);
            }
            // Dead ahead nothing is wanted; dead astern every way round is as good, so turn left.
            return new Vector3d(frame.up()).mul(angle);
        }
    }

    /**
     * The fastest spin that can still stop within {@code radians}, in radians per second, at {@code authority} radians per second
     * squared: the root of {@code rate^2 / (2 * authority) + rate * TICK_SECONDS = radians}. The second term is the tick: a request
     * only acts on the tick after it, and the spin must be gone by then.
     */
    static double stoppableRate(double radians, double authority) {
        if (authority <= 0.0) {
            return 0.0;
        }
        return authority * (Math.sqrt(TICK_SECONDS * TICK_SECONDS + 2.0 * radians / authority) - TICK_SECONDS);
    }

    /**
     * Asks for {@code noseUp}, {@code turnLeft} and {@code rollRight}, radians per second; a key held on an axis has it instead. A
     * null {@code rollRight} asks for no roll, and only while the RCS lock holds it.
     */
    private static Vector3d steer(ThrustAllocator.Frame frame, Request request, double noseUp, double turnLeft, @javax.annotation.Nullable Double rollRight) {
        Vector3dc spin = request.spin();
        Authority authority = request.authority();
        PilotAxes keys = request.keys();
        Vector3d torque = new Vector3d();
        torque.add(axis(frame.right(), keys.pitch(), spin, noseUp, authority.aboutRight(), request.keyRate()));
        torque.add(axis(frame.up(), keys.yaw(), spin, turnLeft, authority.aboutUp(), request.keyRate()));
        if (keys.roll() != 0.0 || request.holdRoll() || rollRight != null) {
            torque.add(axis(frame.forward(), keys.roll(), spin, rollRight == null ? 0.0 : rollRight, authority.aboutForward(), request.keyRate()));
        }
        return torque;
    }

    /**
     * One axis: all of the torque for a key up to {@code keyRate}, otherwise as much of it as closes the gap to {@code wanted} in one
     * tick. Part of an axis ({@link PilotAxes}) asks for that part of the torque, up to that part of {@code keyRate}. The gap is closed by
     * what the thrusters can do that way round: reckoned by the weaker way, the jets that stop a spin stayed shut on a ship with none for
     * the other way, and threw one with few past still at every try. With no key held nothing is asked where stopping costs more than it
     * mends ({@link Ways#stops}).
     */
    private static Vector3d axis(Vector3dc axis, double key, Vector3dc spin, double wanted, Ways ways, double keyRate) {
        if (key != 0.0 && Double.isInfinite(keyRate)) {
            return new Vector3d(axis).mul(key);
        }
        double gap = (key != 0.0 ? key * keyRate : wanted) - spin.dot(axis);
        double authority = ways.toward(gap);
        if (authority <= 0.0 || key == 0.0 && !ways.stops()) {
            return new Vector3d();
        }
        double share = gap / (authority * TICK_SECONDS);
        return new Vector3d(axis).mul(Math.max(-1.0, Math.min(1.0, share)));
    }
}
