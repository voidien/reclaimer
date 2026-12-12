package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Pure thruster-flight math, independent of entities and config so it can be unit tested. */
public final class FlightPhysics {
    /** Straight down: where a planet's weight pulls. */
    public static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);

    /** Blocks a tick downward, 8 a second: past this the HUD stops calling it hovering. */
    public static final double FALLING_SPEED = 0.4;

    private FlightPhysics() {}

    /**
     * One tick of thruster physics.
     *
     * @param velocity  current velocity in blocks/tick
     * @param thrust    un-normalized thrust direction (zero when no key is held)
     * @param powered   false in low power mode: no thrust, no dampener, pure drift
     * @param dampener  inertial dampener enabled
     * @param stats     body stats
     * @return the new velocity, never faster than {@link FlightStats#maxSpeed()} (but for a fall into a black hole: {@link #fallingTop})
     */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats) {
        return step(velocity, thrust, powered, dampener, stats, CloudDrag.NONE);
    }

    /**
     * One tick of thruster physics including dust cloud drag. Drag is physical, so it also applies with the
     * dampener off and in low power mode: inside a cloud velocity decays, and speeds above the cloud's reduced top
     * speed bleed off smoothly instead of snapping.
     */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, CloudDrag drag) {
        return step(velocity, thrust, powered, dampener, stats, drag, 0.0);
    }

    /**
     * One tick of thruster physics under gravity, as on ruined Earth.
     *
     * <p>{@code weight} is the downward acceleration (blocks/tick²) the body must out-thrust; 0 is zero-G and gives
     * exactly the weightless step. With the dampener on, weight comes first: thrust is spent cancelling it (up to the
     * body's whole thrust, see {@link #weightSupport}) and only the remainder steers. A body that cannot cover its
     * weight still falls, but slower, and does not steer. With the dampener off, or without power, the weight pulls in
     * full. Braking happens before weight is added, so a falling body slows to the fall speed its unsupported weight
     * allows instead of being stopped dead.
     */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, CloudDrag drag,
                            double weight) {
        return step(velocity, thrust, powered, dampener, stats, drag, weight, Vec3.ZERO);
    }

    /**
     * Per tick, a body in wind moves this fraction of the way from its own horizontal velocity to the wind's: a free
     * body is carried at wind speed after a few seconds, and a dampener whose brake is stronger than the strongest
     * push ({@code WIND_COUPLING} times the wind speed) holds still. Ships use the same coupling.
     */
    public static final double WIND_COUPLING = 0.02;

    /**
     * One tick of thruster physics under gravity and in wind ({@code wind} is the air's horizontal velocity in
     * blocks/tick; zero anywhere but ruined Earth). The wind acts after thrust and braking, before the cloud and the
     * top speed, so a key or the dampener always has the last word over the drift.
     */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, CloudDrag drag,
                            double weight, Vec3 wind) {
        return step(velocity, thrust, powered, dampener, stats, drag, weight, wind, 0.0);
    }

    /** The same, with {@code side} of the keys held, 0 to 1, off the nose: see {@link #sideShare}. */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, CloudDrag drag,
                            double weight, Vec3 wind, double side) {
        return step(velocity, thrust, powered, dampener, stats, drag, weight, DOWN, wind, side);
    }

    /**
     * The same, with the weight pulling along {@code down}, a unit vector: a Gravity Generator's field can pull any way. The thrusters
     * cancel it the same way whichever way it points.
     */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, CloudDrag drag,
                            double weight, Vec3 down, Vec3 wind, double side) {
        return step(velocity, thrust, powered, dampener, stats, drag, weight, down, wind, side, Vec3.ZERO);
    }

    /**
     * The same, under a black hole's {@code pull}: the change in speed it makes this tick, blocks a tick, which the dampener does not
     * hold against (the owner's answer of 2026-11-13). The dampener brakes everything but the body's speed toward where the pull pulls
     * ({@link #fall}), so an idle body falls in faster and faster and only thrust gets it out: where the pull beats the thrust there is
     * no way back. Speed off that line, and speed away from the hole, it brakes as anywhere. With no {@code escape} given, the fall is held
     * to the top speed: see the last of these for the fall past it. No pull is weak enough to be held: see the next.
     */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, CloudDrag drag,
                            double weight, Vec3 down, Vec3 wind, double side, Vec3 pull) {
        return step(velocity, thrust, powered, dampener, stats, drag, weight, down, wind, side, pull, 0.0);
    }

    /**
     * The same, with a weak pull held ({@link #holdsAgainst}, the owner's answer of 2026-11-14): a powered body whose dampener is on, under
     * a pull weaker than {@code holdShare} of its thrust, is held against it as against a planet's weight. The thrusters spend the pull's
     * worth of their thrust cancelling it and the dampener brakes every way, so an idle body stays where it is. A stronger pull, the
     * dampener off or no power, and the body falls as in the step above.
     */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, CloudDrag drag,
                            double weight, Vec3 down, Vec3 wind, double side, Vec3 pull, double holdShare) {
        return step(velocity, thrust, powered, dampener, stats, drag, weight, down, wind, side, pull, holdShare, 0.0);
    }

    /**
     * The same, with {@code escape}, blocks a tick: how fast a fall from far off would come by where the body is
     * ({@code BlackHoleGravity.escape}), the most a fall may carry it past its top speed ({@link #fallingTop}). Without it (0) the fall is
     * held to the top speed, as for the client's made-up black hole, which the server knows nothing of.
     */
    public static Vec3 step(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, CloudDrag drag,
                            double weight, Vec3 down, Vec3 wind, double side, Vec3 pull, double holdShare, double escape) {
        double startSpeed = velocity.length();
        double support = weightSupport(stats, weight, dampener, powered);
        boolean held = holdsAgainst(pull, stats, powered, dampener, holdShare);
        double holding = held ? pull.length() : 0.0;
        Vec3 fall = held ? Vec3.ZERO : fall(velocity, pull);
        velocity = velocity.subtract(fall);
        if (powered) {
            if (thrust.lengthSqr() > 1.0E-6) {
                Vec3 heading = thrust.normalize();
                if (dampener) {
                    velocity = trimDrift(velocity, heading, stats.sideBrakeDeceleration());
                }
                double steering = stats.acceleration() + stats.sideAcceleration() * side - support - holding;
                if (steering > 0.0) {
                    velocity = velocity.add(heading.scale(steering));
                }
            } else if (dampener) {
                velocity = brake(velocity, stats.brakeDeceleration());
            }
        }
        velocity = velocity.add(fall).add(held ? Vec3.ZERO : pull);
        if (weight > 0.0) {
            velocity = velocity.add(down.scale(weight - support));
        }
        if (wind.x != 0.0 || wind.z != 0.0) {
            velocity = velocity.add(windDrift(velocity, wind));
        }
        if (drag.density() > 0.0) {
            velocity = velocity.scale(1.0 - drag.dragPerTick() * drag.density());
            double cloudMax = stats.maxSpeed() * (1.0 - drag.speedPenalty() * drag.density());
            double speed = velocity.length();
            // Thrust can't push past the cloud's top speed; arriving faster bleeds off gradually.
            double allowed = Math.max(cloudMax, startSpeed * (1.0 - CLOUD_OVERSPEED_BLEED));
            if (speed > allowed) {
                velocity = velocity.scale(allowed / speed);
            }
        }
        if (pull.lengthSqr() == 0.0) {
            return capSpeed(velocity, stats.maxSpeed());
        }
        return capSpeed(velocity, fallingTop(stats.maxSpeed(), held ? 0.0 : fall.length() + pull.length(), startSpeed, escape));
    }

    /**
     * The top speed of a body under a black hole's pull this tick, in blocks a tick (the owner's answer of 2026-11-14, no cap on a fall):
     * its own top speed, or, falling faster than that, how fast it fell toward where the pull pulls at the tick's start and the pull's one
     * tick more ({@code falling}; none under a pull the dampener holds against, {@link #holdsAgainst}). Thrust still stops at the top
     * speed, so only the fall goes past it. Speed past the top speed that is no longer falling, going across or away or held by the
     * dampener, bleeds off at {@link #FALL_OVERSPEED_BLEED} of the tick's start speed {@code startSpeed} a tick, as a dust cloud's
     * overspeed does, rather than going in one tick, a jolt the G-force meter would read. Never more than {@code escape} past the top
     * speed (how fast a fall from far off would come by here, which no fall that starts in the reach passes: a body that brought more
     * speed in, from an Afterburner or a vessel's frame, loses it) nor more than {@link #MOST_FALL}. The server's speed check allows for
     * it ({@code BlackHoleGravity.mostFall}).
     */
    public static double fallingTop(double maxSpeed, double falling, double startSpeed, double escape) {
        double going = Math.max(falling, startSpeed * (1.0 - FALL_OVERSPEED_BLEED));
        double most = Math.min(maxSpeed + Math.max(0.0, escape), MOST_FALL);
        return Math.max(maxSpeed, Math.min(going, most));
    }

    /**
     * The top speed in a big rock's natural gravity, blocks a tick (rock-orbit lever A, the owner's pick of 2026-12-11): the body's own
     * {@code maxSpeed}, or {@code share} of the speed of a circle {@code distance} blocks from the rock's middle under the pull the body
     * feels there ({@code feltPull}, blocks a tick squared: the field's pull times {@code hoverWeightFactor}, as
     * {@code ThrusterFlight.weight} gives it), whichever is more. At a share of 1 a body at its top speed just holds that circle, so a
     * Drone can go round a giant's outer band, where the circle is faster than its own top. A share of 0 leaves the top as it is.
     */
    public static double rockTop(double maxSpeed, double feltPull, double distance, double share) {
        if (!(share > 0.0) || !(feltPull > 0.0) || !(distance > 0.0)) {
            return maxSpeed;
        }
        return Math.max(maxSpeed, share * Math.sqrt(feltPull * distance));
    }

    /**
     * What is left a tick later of a big rock's raise of the top speed ({@code raise}, blocks a tick over the body's own top) as it eases
     * off, once nothing raises it any more (past the field's edge): it falls by the same share each tick, so it goes fast at first and
     * gently at the end, {@link #ROCK_EASE_LEFT} of it left after {@code seconds} (the owner's note on n1211w-da-rock-top-edge: "Not
     * instant, but not slow. Make it feel almost cushioned."). Under {@link #ROCK_EASE_GONE} it is gone; at 0 seconds it goes at once.
     */
    public static double easedRaise(double raise, double seconds) {
        if (!(seconds > 0.0) || !(raise > 0.0)) {
            return 0.0;
        }
        double left = raise * Math.pow(ROCK_EASE_LEFT, 1.0 / (seconds * FlightStats.TICKS_PER_SECOND));
        return left < ROCK_EASE_GONE ? 0.0 : left;
    }

    /** The share of a rock's raise of the top speed left after {@code flight.rockOrbitEaseSeconds} ({@link #easedRaise}). */
    public static final double ROCK_EASE_LEFT = 0.05;
    /** A raise smaller than this, blocks a tick, is gone (a fiftieth of a block a second). */
    static final double ROCK_EASE_GONE = 1.0E-3;

    /** Max fraction of speed shed per tick past the top speed under a black hole's pull, when not falling ({@link #fallingTop}). */
    static final double FALL_OVERSPEED_BLEED = 0.08;

    /**
     * The fastest a fall into a black hole goes, blocks a tick (140 blocks a second): under the server's teleport jump (8 blocks a tick,
     * {@code ServerFlightHandler}), past which the speed check would take each tick for a teleport and look no further.
     */
    public static final double MOST_FALL = 7.0;

    /**
     * Whether the dampener holds a body against {@code pull} (blocks a tick, a tick): it is on and powered, and the pull is weaker than
     * {@code holdShare} of the body's thrust ({@link FlightStats#acceleration}). A share of 0 holds against none.
     */
    public static boolean holdsAgainst(Vec3 pull, FlightStats stats, boolean powered, boolean dampener, double holdShare) {
        double size = pull.length();
        return powered && dampener && size > 0.0 && size < holdShare * stats.acceleration();
    }

    /**
     * The share of the body's thrust spent holding it against a weak pull ({@link #holdsAgainst}), 0 to 1: what the hold costs in energy,
     * as {@link #hoverShare} is for a weight. None when the pull is not held.
     */
    public static double heldShare(Vec3 pull, FlightStats stats, boolean powered, boolean dampener, double holdShare) {
        return holdsAgainst(pull, stats, powered, dampener, holdShare) ? pull.length() / stats.acceleration() : 0.0;
    }

    /** The part of {@code velocity} along {@code pull}'s way, toward where it pulls: none for a body going away, or with no pull. */
    public static Vec3 fall(Vec3 velocity, Vec3 pull) {
        double size = pull.length();
        if (size == 0.0) {
            return Vec3.ZERO;
        }
        Vec3 way = pull.scale(1.0 / size);
        double along = velocity.dot(way);
        return along > 0.0 ? way.scale(along) : Vec3.ZERO;
    }

    /**
     * The share of {@link #WIND_COUPLING} a vessel of {@code mass} feels (i041, the owner's answer of 2026-11-14): all of it up to
     * {@code fullMass}, and above that {@code fullMass / mass}, so the wind's push is a force, the same for every heavier vessel, and
     * twice the mass drifts half as fast to begin with. A mass of nothing or less (Sable has not weighed it yet) feels all of it.
     */
    public static double windShare(double mass, double fullMass) {
        return mass <= fullMass || mass <= 0.0 ? 1.0 : fullMass / mass;
    }

    /** The change of velocity the wind makes this tick: a fraction of the horizontal difference between the air and the body. */
    public static Vec3 windDrift(Vec3 velocity, Vec3 wind) {
        return new Vec3((wind.x - velocity.x) * WIND_COUPLING, 0.0, (wind.z - velocity.z) * WIND_COUPLING);
    }

    /**
     * Acceleration (blocks/tick²) the thrusters spend cancelling {@code weight} this tick: all of it, or all the thrust
     * there is when that is less. Nothing without the dampener (the body is not holding station) or without power.
     */
    public static double weightSupport(FlightStats stats, double weight, boolean dampener, boolean powered) {
        if (!powered || !dampener || weight <= 0.0) {
            return 0.0;
        }
        return Math.min(stats.acceleration(), weight);
    }

    /** The share of the body's thrust spent holding up its weight, 0 to 1: what hovering costs in energy. */
    public static double hoverShare(FlightStats stats, double weight, boolean dampener, boolean powered) {
        double acceleration = stats.acceleration();
        return acceleration <= 0.0 ? 0.0 : weightSupport(stats, weight, dampener, powered) / acceleration;
    }

    /** Max fraction of speed shed per tick when above a cloud's reduced top speed. */
    static final double CLOUD_OVERSPEED_BLEED = 0.08;

    /**
     * Dust cloud drag at a position.
     *
     * @param density      cloud density 0..1 (0 outside clouds)
     * @param dragPerTick  fraction of velocity lost per tick at full density
     * @param speedPenalty top speed reduction at full density
     */
    public record CloudDrag(double density, double dragPerTick, double speedPenalty) {
        public static final CloudDrag NONE = new CloudDrag(0.0, 0.0, 0.0);
    }

    /** How much of the thrust {@code input} asks for is off the nose, 0 to 1: all of it on a side or vertical key alone, none on forward or back alone. */
    public static double sideShare(FlightInput input) {
        double side = input.strafeAxis() * input.strafeAxis() + input.verticalAxis() * input.verticalAxis();
        double all = side + input.forwardAxis() * input.forwardAxis();
        return all <= 0.0 ? 0.0 : Math.sqrt(side / all);
    }

    /**
     * View-relative thrust direction: forward/back along the look vector, strafe along the view's right vector
     * (horizontal, since there is no roll) and up/down along the view's up vector.
     */
    public static Vec3 thrustDirection(float xRot, float yRot, FlightInput input) {
        Vec3 forward = viewVector(xRot, yRot);
        Vec3 up = viewVector(xRot - 90f, yRot);
        Vec3 right = forward.cross(up);
        return forward.scale(input.forwardAxis())
                .add(right.scale(input.strafeAxis()))
                .add(up.scale(input.verticalAxis()));
    }

    /** Same as {@code Entity.calculateViewVector}: yaw 0 looks toward +Z, positive pitch looks down. */
    public static Vec3 viewVector(float xRot, float yRot) {
        float pitch = xRot * Mth.DEG_TO_RAD;
        float yaw = -yRot * Mth.DEG_TO_RAD;
        float cosYaw = Mth.cos(yaw);
        float sinYaw = Mth.sin(yaw);
        float cosPitch = Mth.cos(pitch);
        float sinPitch = Mth.sin(pitch);
        return new Vec3(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
    }

    /**
     * Brakes only the part of {@code velocity} off {@code heading}, a unit vector: a dampener works axis by axis and leaves the axis
     * being thrust along to the thrust, so a body turning with a key held swings its velocity onto its nose.
     */
    public static Vec3 trimDrift(Vec3 velocity, Vec3 heading, double deceleration) {
        Vec3 along = heading.scale(velocity.dot(heading));
        return along.add(brake(velocity.subtract(along), deceleration));
    }

    public static Vec3 brake(Vec3 velocity, double deceleration) {
        double speed = velocity.length();
        if (speed <= deceleration) {
            return Vec3.ZERO;
        }
        return velocity.scale((speed - deceleration) / speed);
    }

    /** {@code stats} with a top speed of no more than {@code cap} blocks a tick; a cap of 0 or less caps nothing (a number not known yet). */
    public static FlightStats capTopSpeed(FlightStats stats, double cap) {
        return cap > 0.0 && stats.maxSpeed() > cap
                ? new FlightStats(stats.mass(), stats.thrust(), stats.brakeForce(), cap, stats.sideBrakeForce(), stats.sideThrust())
                : stats;
    }

    public static Vec3 capSpeed(Vec3 velocity, double maxSpeed) {
        if (velocity.lengthSqr() > maxSpeed * maxSpeed) {
            return velocity.normalize().scale(maxSpeed);
        }
        return velocity;
    }

    /**
     * The part of a {@code hit} that the body brought into it: the hit's size, but no more than the body was already going that way before
     * this tick's thrust ({@code carried}). Thrust held into a wall pushes on it every tick and is no crash; a body braking as it touches down
     * hits with what it kept, not what it had.
     */
    public static Vec3 broughtIn(Vec3 carried, Vec3 hit) {
        double size = hit.length();
        if (size == 0.0) {
            return Vec3.ZERO;
        }
        Vec3 way = hit.scale(1.0 / size);
        double brought = Math.min(size, carried.dot(way));
        return brought > 0.0 ? way.scale(brought) : Vec3.ZERO;
    }

    /** Whether a body going {@code verticalSpeed} blocks a tick is falling: faster down than any body lowers itself on purpose. */
    public static boolean falling(double verticalSpeed) {
        return verticalSpeed < -FALLING_SPEED;
    }

    /** How far a body may move over {@code ticks} ticks before it breaks the speed limit: its top speed for that long, times the tolerance, and some slack. */
    public static double allowedDistance(int ticks, double maxSpeed, double tolerance, double slack) {
        return maxSpeed * ticks * tolerance + slack;
    }

    /** Whether moving from {@code start} to {@code end} over {@code ticks} ticks breaks the speed limit. */
    public static boolean exceedsSpeedLimit(Vec3 start, Vec3 end, int ticks, double maxSpeed, double tolerance, double slack) {
        return start.distanceTo(end) > allowedDistance(ticks, maxSpeed, tolerance, slack);
    }

    /**
     * Degrees a second the roll keys roll a body that turns freely (a Drone, a Mech): a half roll in a second. Space Engineers lets a
     * small grid spin at up to 360 a second and a large one at 180, reached only with gyroscopes enough for its mass; a body here
     * has no spin-up, so it takes the lower of the two.
     */
    public static final double ROLL_SPEED = 180.0;

    /**
     * The most a flying body rolls in a tick, in degrees: {@code rollSpeed} degrees a second, and no faster than it turns
     * ({@code turnPerTick}, infinite for a body too small to turn with weight). A big body's turn is its turn rate over its mass,
     * so its gyros set its roll as they set its turn, up to the roll speed.
     */
    public static double rollPerTick(double rollSpeed, double turnPerTick) {
        return rollPerTick(rollSpeed, 0.0, turnPerTick);
    }

    /**
     * {@link #rollPerTick(double, double)} with the body's roll gyros ({@code rollBoost}, degrees a second, a Compact Gyro's
     * {@code roll_speed}): they add to the roll speed up to twice it, and the body still rolls no faster than it turns, so on a big
     * body only a gyro's turn rate counts.
     */
    public static double rollPerTick(double rollSpeed, double rollBoost, double turnPerTick) {
        double speed = Math.min(rollSpeed + Math.max(0.0, rollBoost), 2.0 * rollSpeed);
        return Math.min(speed / FlightStats.TICKS_PER_SECOND, turnPerTick);
    }
}
