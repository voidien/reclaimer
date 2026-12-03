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
    private String mode = "";

    // The last tick the Helm's speed cap ran (n1201d-debug-helm-cap): what ThrustAllocator.capped was given, kept so the cap line can
    // work the cap out again when it is read. The model, frame and holds are the Helm's own for that tick and never changed after it;
    // the three vectors are copied. Nothing is worked out in the Helm's tick.
    private List<ThrustAllocator.Thruster> capModel = List.of();
    private ThrustAllocator.Frame capFrame;
    private List<? extends Vector3dc> capHolds = List.of();
    private final Vector3d capKeys = new Vector3d();
    private final Vector3d capTurn = new Vector3d();
    private final Vector3d capVelocity = new Vector3d();
    private double cap;
    private double capRamp;

    public void record(Sample sample) {
        samples.add(sample);
        if (samples.size() > TICKS) {
            samples.remove(0);
        }
    }

    /** What the thrusters can do, in degrees a second squared, and how the Helm is steering. */
    public void setup(double[] authority, String mode) {
        this.authority = authority;
        this.mode = mode;
    }

    /**
     * What the Helm gave {@link ThrustAllocator#capped} this tick, in the ship frame: the keys' force, the turn, the holds and the brake,
     * the velocity, the cap and its ramp. Copies three vectors and keeps four references: no allocation, nothing worked out.
     */
    public void cap(List<ThrustAllocator.Thruster> model, ThrustAllocator.Frame frame, Vector3dc keyForce, Vector3dc turn, List<? extends Vector3dc> holds,
                    Vector3dc velocityShipFrame, double cap, double ramp) {
        this.capModel = model;
        this.capFrame = frame;
        this.capHolds = holds;
        this.capKeys.set(keyForce);
        this.capTurn.set(turn);
        this.capVelocity.set(velocityShipFrame);
        this.cap = cap;
        this.capRamp = ramp;
    }

    /**
     * What the speed cap did the last tick it ran, worked out again from what {@link #cap} kept, through ThrustAllocator's own public steps
     * in {@link ThrustAllocator#capped}'s order: the keys' share at the cap (how much of their force is left after the easing up to the
     * cap and both of the cap's passes), how far the turn was cut
     * ({@link ThrustAllocator#turnHold}), and whether it was held or let through for want of a brake.
     */
    public String capLine() {
        if (capFrame == null) {
            return "Cap: the Helm has not flown a ship with a mass yet";
        }
        double speed = capVelocity.length();
        if (speed <= 0.0 || speed < cap - capRamp) {
            return capLine(cap, speed, capRamp, false, 1.0, false, 0.0, true);
        }
        Vector3d none = new Vector3d();
        Vector3d keys = ThrustAllocator.underCap(capKeys, capVelocity, cap, capRamp);
        double first = ThrustAllocator.capShare(capModel, capFrame, keys, none,
                ThrustAllocator.holding(capModel, capFrame, capHolds, none, ThrustAllocator.TurnHold.NONE), capVelocity, cap);
        keys.mul(first);
        ThrustAllocator.TurnHold held = ThrustAllocator.turnHold(capModel, capFrame, keys, capTurn, capHolds, capVelocity, cap, capRamp);
        double[] others = ThrustAllocator.holding(capModel, capFrame, capHolds, capTurn, held);
        keys.mul(ThrustAllocator.capShare(capModel, capFrame, keys, capTurn, held, others, capVelocity, cap));
        double asked = capKeys.length();
        return capLine(cap, speed, capRamp, asked > 0.0, asked > 0.0 ? keys.length() / asked : 1.0, capTurn.lengthSquared() > 0.0, held.cut(),
                ThrustAllocator.canBrake(capModel, capVelocity));
    }

    /**
     * The cap line from its numbers: {@code keysShare} is the part of the keys' force the cap let through (0 to 1, by length),
     * {@code cut} the turn hold's cut (0 for none), {@code brakes} whether any working thruster pushes against the drift.
     */
    static String capLine(double cap, double speed, double ramp, boolean keys, double keysShare, boolean turn, double cut, boolean brakes) {
        String head = String.format(Locale.ROOT, "Cap %.1f b/s: speed %.2f", cap, speed);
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
        if (cut > 0.0) {
            return line + String.format(Locale.ROOT, ", turn cut %.3g, turn held", cut);
        }
        return line + ", turn cut 0, turn not held: it adds no speed";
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

    public List<String> lines() {
        List<String> lines = new ArrayList<>();
        if (samples.isEmpty()) {
            lines.add("Nothing steered yet");
            lines.add(capLine());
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
        int lag = lag();
        lines.add(lag < 0 ? "Lag: the spin has hardly changed, change the turn and ask again" : "Lag: about " + lag + " ticks from asking to turning");
        lines.add(capLine());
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
