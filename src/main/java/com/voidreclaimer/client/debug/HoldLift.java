package com.voidreclaimer.client.debug;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.FlightPhysics;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * The numbers of the hold-lift readout ({@code /vrclient holdlift}, row n1220c-idea-hold-lift-readout; debug only, read only): why a held
 * body does or doesn't lift off when Space is held. Space lets a held Mech go (its thrusters engage) and it then flies against the pull
 * the field puts on a flyer ({@code ThrusterFlight.weight}: the field's pull times {@code hoverWeightFactor}), so the readout sets the
 * hold's pull, the body's thrust along the way out and what one tick of Space gives from rest beside the energy and what is held down.
 * Pure: the overlay ({@link HoldLiftOverlay}) gathers a {@link Reading} each second, this words it. The net is the game's own flight
 * step ({@link FlightPhysics#step}) from rest, so it cannot drift from what the thrusters do.
 */
public final class HoldLift {
    private HoldLift() {}

    /** Ticks a second. */
    static final double TICKS = FlightStats.TICKS_PER_SECOND;
    /** Under this speed out, blocks a second, a body pushing out on paper counts as not getting away. */
    static final double SLOW_OUT = 0.5;

    /**
     * One second of the readout. Accelerations are blocks a tick squared, speeds blocks a second.
     *
     * @param frame    what holds the body ("the rock" or "a vessel"), null when it isn't held
     * @param holdPull the hold's pull, NaN when not held
     * @param weight   the pull a flyer here must beat ({@code ThrusterFlight.weight}), 0 with no pull
     * @param thrust   the body's thrust over its mass ({@link FlightStats#acceleration})
     * @param side     what the side and vertical keys add ({@link FlightStats#sideAcceleration})
     * @param along    the share of Space's thrust that points along the way out, -1 to 1 (NaN with no way out)
     * @param net      what one tick of Space gives from rest along the way out ({@link #netOut})
     * @param speedOut how fast it went out over the last second, NaN before a second is seen
     * @param energyPerSecond the energy's change over the last second, NaN before a second is seen
     * @param engaged  its thrusters are engaged (a Mech that takes off)
     * @param flying   it flies on its thrusters now
     * @param keys     the movement keys held ({@link #keys})
     */
    public record Reading(@Nullable String frame, double holdPull, double weight, double thrust, double side, double along, double net,
                          double speedOut, float energy, float capacity, double energyPerSecond, boolean lowPower, boolean switchedOff,
                          boolean engaged, boolean flying, boolean dampener, boolean spaceHeld, String keys) {
        boolean held() {
            return frame != null;
        }
    }

    /**
     * What one tick of {@code thrust} (Space's, a heading of length one) gives a body at rest along {@code out}, blocks a tick squared: the
     * game's flight step ({@link FlightPhysics#step}) from rest with no cloud, wind or black hole, under {@code weight} along {@code down}.
     */
    public static double netOut(Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, double weight, Vec3 down, double side, Vec3 out) {
        Vec3 next = FlightPhysics.step(Vec3.ZERO, thrust, powered, dampener, stats, FlightPhysics.CloudDrag.NONE, weight, down, Vec3.ZERO, side,
                Vec3.ZERO, 0.0, 0.0);
        return next.dot(out);
    }

    /** The share of {@code thrust} along {@code out}, -1 to 1; NaN when either has no length. */
    public static double along(Vec3 thrust, Vec3 out) {
        double lengths = thrust.length() * out.length();
        return lengths > 1.0E-9 ? thrust.dot(out) / lengths : Double.NaN;
    }

    /** The change per second from {@code before} to {@code now} over {@code ticks}; NaN with no ticks. */
    public static double perSecond(double before, double now, int ticks) {
        return ticks > 0 ? (now - before) * TICKS / ticks : Double.NaN;
    }

    /** The movement keys held, in the order a player names them ("Space W Shift"), or "none". */
    public static String keys(boolean space, boolean forward, boolean left, boolean back, boolean right, boolean shift, boolean sprint) {
        StringBuilder held = new StringBuilder();
        String[] names = {"Space", "W", "A", "S", "D", "Shift", "Ctrl"};
        boolean[] down = {space, forward, left, back, right, shift, sprint};
        for (int i = 0; i < names.length; i++) {
            if (down[i]) {
                held.append(held.isEmpty() ? "" : " ").append(names[i]);
            }
        }
        return held.isEmpty() ? "none" : held.toString();
    }

    /** Why the body does or does not lift off, the first that holds: the line the readout ends with. */
    public static String why(Reading reading) {
        if (!reading.held() && !(reading.weight() > 0.0)) {
            return "not held, no pull here: nothing to lift off from";
        }
        if (reading.switchedOff()) {
            return "thrusters switched off: Space does not lift (the switch key turns them on)";
        }
        if (!(reading.thrust() > 0.0)) {
            return "no thrust: this body has nothing to lift with";
        }
        if (reading.lowPower()) {
            return "low power: no thrust until the power comes back";
        }
        if (!(reading.net() > 0.0)) {
            return String.format(Locale.ROOT, "Space's thrust along the way out does not beat the weight: net %s b/s²", signed(perSecond2(reading.net()), 2));
        }
        if (reading.held()) {
            return reading.engaged() ? "engaged, still held: waiting for the server to let go"
                    : String.format(Locale.ROOT, "held: Space lets go and gives %s b/s² out", signed(perSecond2(reading.net()), 2));
        }
        if (reading.spaceHeld() && Double.isFinite(reading.speedOut()) && reading.speedOut() < SLOW_OUT) {
            return String.format(Locale.ROOT, "Space gives %s b/s² out on paper, but it went out only %.2f b/s: something else holds it back",
                    signed(perSecond2(reading.net()), 2), reading.speedOut());
        }
        return String.format(Locale.ROOT, "lifts: Space gives %s b/s² out", signed(perSecond2(reading.net()), 2));
    }

    /** The readout's lines, the verdict ({@link #why}) last. */
    public static List<String> lines(Reading reading) {
        List<String> lines = new ArrayList<>();
        lines.add(reading.held()
                ? String.format(Locale.ROOT, "HOLD LIFT  held by %s, pull %.4f b/t² (%.2f g)", reading.frame(), reading.holdPull(), g(reading.holdPull()))
                : reading.weight() > 0.0 ? "HOLD LIFT  not held, " + (reading.flying() ? "flying" : "not flying") + " in a pull"
                : "HOLD LIFT  not held");
        lines.add(String.format(Locale.ROOT, "thrust %.4f + side %.4f b/t², %s along the way out",
                reading.thrust(), reading.side(), Double.isNaN(reading.along()) ? "none" : (Math.round(reading.along() * 100.0) + "%")));
        lines.add(String.format(Locale.ROOT, "weight as a flyer %.4f b/t² (%.2f g)", reading.weight(), g(reading.weight())));
        lines.add(String.format(Locale.ROOT, "net out with Space %s b/t² (%s b/s²); moved out %s", signed(reading.net(), 4), signed(perSecond2(reading.net()), 2),
                Double.isFinite(reading.speedOut()) ? String.format(Locale.ROOT, "%+.2f b/s", reading.speedOut()) : "(a second not seen yet)"));
        lines.add(String.format(Locale.ROOT, "energy %.1f/%.0f (%s); low power %s", reading.energy(), reading.capacity(),
                Double.isFinite(reading.energyPerSecond()) ? String.format(Locale.ROOT, "%+.1f/s", reading.energyPerSecond()) : "rate not seen yet",
                reading.lowPower() ? "YES" : "no"));
        lines.add(String.format(Locale.ROOT, "thrusters %s, %s, %s; dampener %s; keys: %s", reading.switchedOff() ? "switched off" : "on",
                reading.engaged() ? "engaged" : "not engaged", reading.flying() ? "flying" : "not flying", reading.dampener() ? "on" : "off", reading.keys()));
        lines.add("-> " + why(reading));
        return lines;
    }

    /** Blocks a tick squared as blocks a second squared. */
    static double perSecond2(double perTick2) {
        return perTick2 * TICKS * TICKS;
    }

    private static double g(double pull) {
        return Double.isFinite(pull) ? pull / com.voidreclaimer.space.GravityField.NORMAL : 0.0;
    }

    /** {@code value} with its sign, to {@code decimals} places. */
    static String signed(double value, int decimals) {
        return String.format(Locale.ROOT, "%+." + decimals + "f", value);
    }
}
