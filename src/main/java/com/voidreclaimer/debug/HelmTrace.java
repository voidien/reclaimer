package com.voidreclaimer.debug;

import com.voidreclaimer.ship.ThrustAllocator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The last two seconds of a Helm's steering, to tune it from: what the pilot asked for, what the ship did, and how long the ship took
 * to answer. Pure, so the lag can be tested. {@code /void_reclaimer debug helm} prints it.
 */
public final class HelmTrace {
    /** One tick. Axes are pitch, yaw and roll, as the pilot names them; spin in degrees a second. */
    public record Sample(float mouseRight, float mouseUp, double[] wanted, double[] spin) {
    }

    private static final int TICKS = 40;
    /** The longest lag looked for, in ticks. */
    static final int MOST_LAG = 6;
    /** Below this much movement in spin there is nothing to measure a lag from, in degrees a second. */
    private static final double STILL = 0.5;
    private static final String[] AXES = {"pitch", "yaw", "roll"};

    private final List<Sample> samples = new ArrayList<>();
    private double[] authority = {0, 0, 0};
    private List<String> oneWays = List.of();
    private String mode = "";

    // The last tick the Helm's speed cap ran (n1201d-debug-helm-cap): what ThrustAllocator.capped was given, kept so the cap line can
    // work the cap out again when it is read, and the game tick it ran on, so a line read after the ship stopped flying says it is old.
    // The model, frame and holds are the Helm's own for that tick and never changed after it; the three vectors are copied. Nothing is
    // worked out in the Helm's tick.
    private List<ThrustAllocator.Thruster> capModel = List.of();
    private ThrustAllocator.Frame capFrame;
    private List<? extends Vector3dc> capHolds = List.of();
    private final Vector3d capKeys = new Vector3d();
    private final Vector3d capTurn = new Vector3d();
    private final Vector3d capVelocity = new Vector3d();
    private double cap;
    private double capRamp;
    private long capTick;

    public void record(Sample sample) {
        samples.add(sample);
        if (samples.size() > TICKS) {
            samples.remove(0);
        }
    }

    /** What the thrusters can do, in degrees a second squared, and how the Helm is steering. */
    public void setup(double[] authority, List<String> oneWays, String mode) {
        this.authority = authority;
        this.oneWays = oneWays;
        this.mode = mode;
    }

    /**
     * What the Helm gave {@link ThrustAllocator#capped} on game tick {@code tick}, in the ship frame: the keys' force, the turn, the holds
     * and the brake, the velocity, the cap and its ramp. Copies three vectors and keeps four references: no allocation, nothing worked out.
     */
    public void cap(List<ThrustAllocator.Thruster> model, ThrustAllocator.Frame frame, Vector3dc keyForce, Vector3dc turn, List<? extends Vector3dc> holds,
                    Vector3dc velocityShipFrame, double cap, double ramp, long tick) {
        this.capModel = model;
        this.capFrame = frame;
        this.capHolds = holds;
        this.capKeys.set(keyForce);
        this.capTurn.set(turn);
        this.capVelocity.set(velocityShipFrame);
        this.cap = cap;
        this.capRamp = ramp;
        this.capTick = tick;
    }

    /**
     * The cap worked out again from what {@link #cap} kept: {@code keys} the keys' force as the cap left it, {@code held} the turn's hold,
     * {@code others} the throttles the holds and the brake open with the turn so held. Through these, {@link ThrustAllocator#throttles} and
     * the most of each with {@code others} are what {@link ThrustAllocator#capped} set, which the tests check.
     */
    record CapReading(Vector3d keys, ThrustAllocator.TurnHold held, double[] others) {
    }

    /**
     * {@link CapReading} for the last sample, through ThrustAllocator's own public steps in {@link ThrustAllocator#capped}'s order: the
     * easing up to the cap ({@code underCap}), the keys' share against the holds alone ({@code capShare}), the turn's hold
     * ({@code turnHold}), the holds with the turn held ({@code holding}) and the keys' share again with the turn held. Null with no sample.
     */
    CapReading capReading() {
        if (capFrame == null) {
            return null;
        }
        Vector3d none = new Vector3d();
        Vector3d keys = ThrustAllocator.underCap(capKeys, capVelocity, cap, capRamp);
        keys.mul(ThrustAllocator.capShare(capModel, capFrame, keys, none,
                ThrustAllocator.holding(capModel, capFrame, capHolds, none, ThrustAllocator.TurnHold.NONE), capVelocity, cap));
        ThrustAllocator.TurnHold held = ThrustAllocator.turnHold(capModel, capFrame, keys, capTurn, capHolds, capVelocity, cap, capRamp);
        double[] others = ThrustAllocator.holding(capModel, capFrame, capHolds, capTurn, held);
        keys.mul(ThrustAllocator.capShare(capModel, capFrame, keys, capTurn, held, others, capVelocity, cap));
        return new CapReading(keys, held, others);
    }

    /**
     * What the speed cap did the last tick it ran, worked out again from what {@link #cap} kept ({@link #capReading}), with how long ago
     * that was at game tick {@code now}: the keys' share at the cap (how much of their force is left after the easing up to the cap and
     * both of the cap's passes), whether the turn was held ({@link ThrustAllocator#turnHold}) and how much of its turn the thruster most
     * along the drift kept, or whether it was let through for want of a brake.
     */
    public String capLine(long now) {
        CapReading reading = capReading();
        if (reading == null) {
            return "Cap: the Helm has not flown a ship with a mass yet";
        }
        long age = now - capTick;
        double speed = capVelocity.length();
        double asked = capKeys.length();
        boolean held = reading.held().cut() > 0.0;
        return capLine(cap, speed, capRamp, age, asked > 0.0, asked > 0.0 ? reading.keys().length() / asked : 1.0, capTurn.lengthSquared() > 0.0,
                held, held ? keptMostAlong(reading.held()) : 1.0, ThrustAllocator.canBrake(capModel, capVelocity));
    }

    /** The share of its turn that the working thruster pushing most along the hold's drift keeps ({@link ThrustAllocator.TurnHold#kept}). */
    private double keptMostAlong(ThrustAllocator.TurnHold held) {
        ThrustAllocator.Thruster most = null;
        for (ThrustAllocator.Thruster t : capModel) {
            if (t.maxForce() > 0.0 && (most == null || t.push().dot(held.drift()) > most.push().dot(held.drift()))) {
                most = t;
            }
        }
        return most == null ? 1.0 : held.kept(most);
    }

    /** When the sample was taken, {@code age} ticks before the line is read: the cap runs each tick a Helm flies a ship with a mass. */
    static String when(long age) {
        if (age <= 0) {
            return "this tick";
        }
        return age == 1 ? "last tick" : "stale, " + age + " ticks ago";
    }

    /**
     * The cap line from its numbers: {@code age} ticks since the sample, {@code keysShare} the part of the keys' force the cap let
     * through (0 to 1, by length), {@code held} whether the turn's hold cut anything, {@code kept} the share of its turn the thruster most
     * along the drift kept (0 to 1), {@code brakes} whether any working thruster pushes against the drift.
     */
    static String capLine(double cap, double speed, double ramp, long age, boolean keys, double keysShare, boolean turn, boolean held, double kept,
                          boolean brakes) {
        String head = String.format(Locale.ROOT, "Cap %.1f b/s, %s: speed %.2f", cap, when(age), speed);
        if (speed <= 0.0 || speed < cap - ramp) {
            return head + ", below the cap";
        }
        String line = head + (keys ? String.format(Locale.ROOT, ", keys' share %.2f", keysShare) : ", no keys");
        if (!turn) {
            return line + ", no turn asked" + (brakes ? "" : ", no brake against the drift");
        }
        if (!brakes) {
            return line + ", turn let through: no brake";
        }
        if (held) {
            return line + String.format(Locale.ROOT, ", turn held: the thruster most along the drift keeps %.3f of its turn", kept);
        }
        return line + ", turn not held: it adds no speed";
    }

    /** What the thrusters could do when the Helm last steered: pitch, yaw and roll, in degrees a second squared. */
    public double[] authority() {
        return authority.clone();
    }

    /**
     * Ticks from a wanted turn to the ship's spin changing, on the axis that moved most: the offset where the two line up best.
     * Negative when the ship's spin has hardly changed: at rest, or turning steadily.
     */
    public int lag() {
        int axis = busiestAxis();
        if (axis < 0) {
            return -1;
        }
        int best = 0;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int lag = 0; lag <= MOST_LAG; lag++) {
            double score = 0;
            for (int i = lag + 1; i < samples.size(); i++) {
                score += samples.get(i - lag).wanted()[axis] * (samples.get(i).spin()[axis] - samples.get(i - 1).spin()[axis]);
            }
            if (score > bestScore) {
                bestScore = score;
                best = lag;
            }
        }
        return best;
    }

    private int busiestAxis() {
        int busiest = -1;
        double most = STILL;
        for (int axis = 0; axis < AXES.length; axis++) {
            double low = Double.MAX_VALUE;
            double high = -Double.MAX_VALUE;
            for (Sample sample : samples) {
                low = Math.min(low, sample.spin()[axis]);
                high = Math.max(high, sample.spin()[axis]);
            }
            if (high - low > most) {
                most = high - low;
                busiest = axis;
            }
        }
        return busiest;
    }

    /** What {@code debug helm} prints, read at game tick {@code now}. */
    public List<String> lines(long now) {
        List<String> lines = new ArrayList<>();
        if (samples.isEmpty()) {
            lines.add("Nothing steered yet");
            lines.add(capLine(now));
            return lines;
        }
        Sample last = samples.get(samples.size() - 1);
        float right = 0f;
        float up = 0f;
        for (Sample sample : samples) {
            right += sample.mouseRight();
            up += sample.mouseUp();
        }
        lines.add("Steering: " + mode + ", " + samples.size() + " ticks kept");
        lines.add(String.format(Locale.ROOT, "Mouse in those ticks: %.1f right, %.1f up, degrees", right, up));
        lines.add("Wanted turn now, -1 to 1: " + three(last.wanted(), "%.2f"));
        lines.add("Real spin now, degrees a second: " + three(last.spin(), "%.1f"));
        lines.add("Authority, degrees a second squared: " + three(authority, "%.0f"));
        if (!oneWays.isEmpty()) {
            lines.add("One way round: " + String.join("; ", oneWays));
        }
        int lag = lag();
        lines.add(lag < 0 ? "Lag: the spin has hardly changed, change the turn and ask again" : "Lag: about " + lag + " ticks from asking to turning");
        lines.add(capLine(now));
        return lines;
    }

    private static String three(double[] values, String format) {
        List<String> parts = new ArrayList<>();
        for (int axis = 0; axis < AXES.length; axis++) {
            parts.add(AXES[axis] + " " + String.format(Locale.ROOT, format, values[axis]));
        }
        return String.join(", ", parts);
    }
}
