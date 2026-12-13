package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import net.minecraft.world.phys.Vec3;

/**
 * G-force as the owner answered it (2026-11-05, docs/design/plans.md, "G-force"). It is read the way an accelerometer reads: a body held
 * still on a deck under full gravity feels 1 g, and one falling freely feels nothing. A crash counts as the speed it lost, spent over a
 * twentieth of a tick, so a hit at 5 blocks a second reads about 60 g. The load builds up and cools down like heat, so a short burst
 * does no harm and a long hard pull does; 10 g held or 62.5 g at once is the limit, both in config. Pure and config-free, so it is unit
 * tested: the limits and the times come in as arguments.
 */
public final class GForce {
    /** One g, in blocks a tick squared: vanilla's gravity, and a full-strength Gravity Generator's pull. */
    public static final double G = 0.08;
    /** A crash spends the speed it lost over this much of a tick (the owner's follow-up of 2026-11-05). */
    public static final double IMPACT_TICKS = 1.0 / 20.0;
    private static final double TICKS_PER_SECOND = 20.0;

    private GForce() {}

    /**
     * What an accelerometer reads over one tick, in g: the change in velocity, less what the fields pulled. {@code pull} is the
     * acceleration a free body would have had this tick from gravity and gravity fields, in blocks a tick squared, pointing the way it
     * pulls. Held still on a deck under 1 g, the reading is 1; falling with the field, 0. Thrust, braking, drag and a ship carrying the
     * body all read. Velocities are in blocks a tick.
     */
    public static double reading(Vec3 before, Vec3 now, Vec3 pull) {
        double x = now.x - before.x - pull.x;
        double y = now.y - before.y - pull.y;
        double z = now.z - before.z - pull.z;
        return Math.sqrt(x * x + y * y + z * z) / G;
    }

    /** A hit that took {@code speedLost} blocks a tick off a body, in g: the speed lost spent over {@link #IMPACT_TICKS}. */
    public static double impact(double speedLost) {
        return speedLost > 0.0 ? speedLost / IMPACT_TICKS / G : 0.0;
    }

    /** The speed lost, in blocks a tick, that reads {@code g} as a hit: the inverse of {@link #impact}. */
    public static double speedForImpact(double g) {
        return Math.max(0.0, g) * G * IMPACT_TICKS;
    }

    /**
     * The share of the gap a load closes each tick, for a load that gets about two thirds of the way to a steady reading in
     * {@code seconds}: {@code 1 - e^(-1 / ticks)}. Zero or less closes it at once.
     */
    public static double share(double seconds) {
        return seconds > 0.0 ? 1.0 - Math.exp(-1.0 / (seconds * TICKS_PER_SECOND)) : 1.0;
    }

    /**
     * The held load after one more tick at {@code reading}, in g, like heat: it climbs toward a higher reading by {@code rise} of the gap
     * and falls toward a lower one by {@code fall} (each from {@link #share}). A steady reading is reached in the end, so a body held at
     * 11 g goes over a 10 g limit after a while, and one at 9 g never does. A reading that is not a number leaves the load as it was.
     */
    public static double load(double load, double reading, double rise, double fall) {
        if (!Double.isFinite(reading) || reading < 0.0) {
            return load;
        }
        double share = reading > load ? rise : fall;
        return load + (reading - load) * Math.min(1.0, Math.max(0.0, share));
    }

    /**
     * How many ticks a steady {@code reading} takes to bring a load from 0 to {@code limit}, at {@code rise} a tick; infinite if it never
     * gets there. The HUD's warning and the tests read it.
     */
    public static double ticksToReach(double reading, double limit, double rise) {
        if (reading <= limit || limit <= 0.0) {
            return limit <= 0.0 ? 0.0 : Double.POSITIVE_INFINITY;
        }
        if (rise >= 1.0) {
            return 1.0;
        }
        if (rise <= 0.0) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.ceil(Math.log(1.0 - limit / reading) / Math.log(1.0 - rise));
    }

    /**
     * Room on top of what a body's own flight can do in a tick, in g, for what {@link #mostReported} does not count: the wind on Earth
     * and rounding.
     */
    public static final double REPORT_ROOM = 1.0;
    /** A client reports its reading to this step, in g (G-force, step 2b). */
    public static final double REPORT_STEP = 0.05;
    /** A client reports an unchanged reading again after this many ticks while it is not 0: a server that started its track again hears it. */
    public static final int REPORT_AGAIN_TICKS = 20;

    /**
     * The most a body its own client flies can read in one tick from its own flight, in g, which a client's report is held to: thrust
     * on its nose and sides, the dampener trimming drift, a dust cloud's drag and overspeed bleed at {@code stats}' top speed, the weight
     * its thrusters hold up ({@code weight}, blocks a tick squared) and the pull of gravity ({@code pull}, the same), and
     * {@link #REPORT_ROOM}. A wall, a landing, a winch or a ship's push may change its speed faster: a crash comes to the server whole
     * on its own (BodyCrashPayload), and the rest is read as no more than this.
     */
    public static double mostReported(FlightStats stats, double pull, double weight, double cloudDrag) {
        double flight = stats.acceleration() + stats.sideAcceleration() + stats.sideBrakeDeceleration()
                + stats.maxSpeed() * (cloudDrag + FlightPhysics.CLOUD_OVERSPEED_BLEED);
        double most = (Math.max(0.0, flight) + Math.abs(pull) + Math.abs(weight)) / G + REPORT_ROOM;
        return Double.isFinite(most) ? most : REPORT_ROOM;
    }

    /** The HUD is told a body's reading and load to this step, in g (G-force, step 4): a change it would not show is not sent. */
    public static final double SHOWN_STEP = 0.1;

    /** {@code g} as the HUD is told it: to the nearest {@link #SHOWN_STEP}; 0 for a value that is not a number or is below 0. */
    public static double shown(double g) {
        return Double.isFinite(g) && g > 0.0 ? Math.round(g / SHOWN_STEP) * SHOWN_STEP : 0.0;
    }

    /** {@code g} as a client reports it: to the nearest {@link #REPORT_STEP}; 0 for a reading that is not a number or is below 0. */
    public static double reported(double g) {
        return Double.isFinite(g) && g > 0.0 ? Math.round(g / REPORT_STEP) * REPORT_STEP : 0.0;
    }

    /**
     * Whether a client sends its rounded reading {@code reported} now: when it differs from the last it sent, {@code sent}, or when
     * {@link #REPORT_AGAIN_TICKS} have passed since that one ({@code ticksSince}) and it is not 0.
     */
    public static boolean reportDue(double reported, double sent, int ticksSince) {
        return Math.abs(reported - sent) > REPORT_STEP / 2.0 || reported > 0.0 && ticksSince >= REPORT_AGAIN_TICKS;
    }

    /** How far {@code value} is over {@code limit}, as a share of the limit: 0 at or under it, 1 at twice it. A limit of 0 or less is off. */
    public static double over(double value, double limit) {
        return limit > 0.0 && value > limit ? value / limit - 1.0 : 0.0;
    }
}
