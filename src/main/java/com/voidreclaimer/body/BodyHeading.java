package com.voidreclaimer.body;

import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.api.body.FlightStats;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Where a body points, in Minecraft's degrees, and its roll about that, positive to the right as a flight roll is
 * ({@link FlightAttitude}). The view turns at once and a big body follows it, as fast as its weight lets it: the view asks and the
 * heading answers, turning by the shortest rotation between the two whole turns, so a view that loops over the top (its yaw and roll
 * turned half round) is followed over the top too. A smaller body's heading is its view. Pure, so it can be unit tested.
 */
public record BodyHeading(float yaw, float pitch, float roll) {
    /** Unrolled. */
    public BodyHeading(float yaw, float pitch) {
        this(yaw, pitch, 0f);
    }

    /**
     * Degrees a second for each unit of turn rate per unit of mass. A basic Ship turns at 45, a basic Shuttle at 123 and a basic Titan at
     * 15: half turns of 4, 1.5 and 12 seconds, the owner's numbers. Weight scales it, so a loaded body turns slower than an empty one.
     */
    public static final double TURN_FACTOR = 2400.0;
    /** A body with nothing to help it turn still turns, or it could only ever face one way. Degrees a second. */
    public static final double SLOWEST_TURN = 6.0;
    /** Degrees a second, so a big body stripped of its weight still doesn't whip round. */
    public static final double FASTEST_TURN = 240.0;
    /** The smallest size class that turns with weight, the Ship's. */
    private static final int HEAVY_RANK = 2;
    /** A turn eases in over its last few degrees, each tick going this share of what is left: the 3 a second the Helm's aim uses. */
    private static final double EASE = 0.15;
    /** Degrees from the view at which a turn is over. */
    private static final double ARRIVED = 0.02;
    /** How many times a turn is halved to fit, when the whole of it needs more of a push than a tick allows. */
    private static final int HALVINGS = 3;

    /**
     * Where a turn got to.
     *
     * @param heading where the body points now
     * @param push    how far that moved it, in blocks: a move, not a speed
     */
    public record Turn(BodyHeading heading, Vec3 push) {}

    /** The most a body can turn in a tick, in degrees. A body too small to turn with weight has no limit. */
    public static double degreesPerTick(BodyStats stats, double factor, double slowest, double fastest) {
        if (stats.sizeRank() < HEAVY_RANK) {
            return Double.POSITIVE_INFINITY;
        }
        return Mth.clamp(factor * stats.turnRate() / stats.mass(), slowest, fastest) / FlightStats.TICKS_PER_SECOND;
    }

    /** The next heading on the way to an unrolled view: {@link #toward(float, float, float, double)} with no roll. */
    public BodyHeading toward(float viewYaw, float viewPitch, double degreesPerTick) {
        return toward(viewYaw, viewPitch, 0f, degreesPerTick);
    }

    /**
     * The next heading on the way to the view, by the shortest rotation between the two whole turns, {@code degreesPerTick} of it at
     * most, easing in over the last few degrees. Yaw, pitch and roll arrive together, and exactly.
     */
    public BodyHeading toward(float viewYaw, float viewPitch, float viewRoll, double degreesPerTick) {
        BodyHeading view = new BodyHeading(viewYaw, viewPitch, viewRoll);
        double left = degreesTo(view);
        if (Double.isInfinite(degreesPerTick) || left <= ARRIVED) {
            return view;
        }
        return partWay(view, Math.min(degreesPerTick, left * EASE) / left);
    }

    /** {@code to}, or as far toward it as {@code degrees} goes, by the shortest rotation. */
    public BodyHeading atMost(BodyHeading to, double degrees) {
        double left = degreesTo(to);
        return left <= degrees ? to : partWay(to, degrees / left);
    }

    /** The angle of the shortest rotation from this heading to {@code to}, in degrees. */
    public double degreesTo(BodyHeading to) {
        double dot = Math.abs(rotation().dot(to.rotation()));
        return Math.toDegrees(2.0 * Math.acos(Math.min(1.0, dot)));
    }

    /**
     * This turn as a rotation of the world from a body built looking along -Z with +Y up: {@code BodyBoxes.turn} and the model's
     * {@code BodyLook.turn} with no rig yaw.
     */
    public Quaterniond rotation() {
        return new Quaterniond()
                .rotationY(Math.toRadians(180.0 - yaw))
                .rotateX(Math.toRadians(-pitch))
                .rotateZ(Math.toRadians(-roll));
    }

    /** {@code share} of the way to {@code to} by the shortest rotation: a heading drawn between two ticks. */
    public BodyHeading lerp(BodyHeading to, double share) {
        return share <= 0.0 || equals(to) ? this : share >= 1.0 ? to : partWay(to, share);
    }

    /** {@code share} of the shortest rotation to {@code to}, with the yaw nearest this one's (never wrapped). */
    private BodyHeading partWay(BodyHeading to, double share) {
        return of(rotation().slerp(to.rotation(), share), yaw);
    }

    /**
     * The heading whose {@link #rotation} is {@code turned}: a body stood some other way (parked in a ship's frame) as the yaw, pitch
     * and roll it flies by. Where it points straight up or down any yaw would do, and it takes the one nearest {@code nearYaw}.
     */
    public static BodyHeading of(org.joml.Quaterniondc turned, float nearYaw) {
        Vector3d forward = turned.transform(new Vector3d(0.0, 0.0, -1.0));
        Vector3d up = turned.transform(new Vector3d(0.0, 1.0, 0.0));
        Vec3 f = new Vec3(forward.x, forward.y, forward.z);
        Vec3 u = new Vec3(up.x, up.y, up.z);
        FlightAttitude at = FlightAttitude.of(new FlightAttitude.Basis(f, u, f.cross(u)), nearYaw);
        return new BodyHeading(at.yaw(), at.pitch(), at.roll());
    }

    /**
     * Turns as far toward {@code next} as the blocks allow. A long body swings its nose much further than it turns, so a turn the push
     * limit refuses may fit when it is halved: a heavy body nudging off a wall turns more slowly, and does not stop dead. If no share of
     * it fits the heading stays, and the view keeps going.
     *
     * @param next   where the body would go with nothing in the way
     * @param boxes  the body's boxes at a heading, in the same order each time
     * @param blocks all that can stop it, out to {@link BodyBoxes#MOST_PUSH} from the boxes at {@code next}
     */
    public Turn turn(BodyHeading next, Function<BodyHeading, List<BodyBoxes.Box>> boxes, List<BodyBoxes.Box> blocks) {
        if (equals(next)) {
            return new Turn(this, Vec3.ZERO);
        }
        List<BodyBoxes.Box> now = boxes.apply(this);
        double share = 1.0;
        for (int i = 0; i <= HALVINGS; i++) {
            BodyHeading heading = i == 0 ? next : partWay(next, share);
            Optional<Vec3> push = BodyBoxes.turnPush(now, boxes.apply(heading), blocks);
            if (push.isPresent()) {
                return new Turn(heading, push.get());
            }
            share /= 2.0;
        }
        return new Turn(this, Vec3.ZERO);
    }
}
