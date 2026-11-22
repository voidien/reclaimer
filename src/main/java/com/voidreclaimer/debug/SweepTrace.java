package com.voidreclaimer.debug;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * One ship's last {@link #STEPS} physics steps in the sweep of fast ships ({@code ship/motion/ShipSweeper}), to judge it from: what each
 * step met, whether it was slowed to end the step touching, stopped going deeper, or pushed by another ship, how many passes it took,
 * and what it got back after. Pure, so it can be tested. {@code /void_reclaimer debug sweep} prints it.
 */
public final class SweepTrace {
    /** How many steps are kept: two seconds at Sable's two steps a tick. */
    public static final int STEPS = 40;

    /** Something a step did to the ship. */
    public sealed interface Event permits Slowed, Stopped, Pushed, Turned {
        /** The pass of the step it came in, from 1. */
        int pass();
    }

    /** It would meet {@code with} {@code time} through the step, so it goes only {@code share} of its step. */
    public record Slowed(int pass, String with, double time, double share) implements Event {}

    /** It touched {@code with} and was closing at {@code closing} blocks a second, of which it lost {@code taken}. */
    public record Stopped(int pass, String with, double closing, double taken) implements Event {}

    /** Another ship, {@code by}, stopped against it and gave it {@code given} blocks a second. */
    public record Pushed(int pass, String by, double given) implements Event {}

    /**
     * Its turn drove the touching point into {@code with} at {@code closing} blocks a second, and the turn stop took {@code x}, {@code y} and
     * {@code z} off its spin (radians a second about the world's axes, the one change), so its turning energy went from {@code energyBefore}
     * to {@code energyAfter} (NaN with no mass tracker). {@code weighed} is whether that change was the push's, weighed by its inertia, and
     * not the smallest change of spin; {@code swing} is how fast the change moves its furthest block, in blocks a second, and {@code again}
     * and {@code crash} whether that was past what the sweep looks at again and past what counts as a turn stop for the crash.
     */
    public record Turned(int pass, String with, double closing, double x, double y, double z, double energyBefore, double energyAfter, double swing,
                         boolean weighed, boolean again, boolean crash) implements Event {}

    /** One physics step. Filled in while the step is swept, and after it with what was given back. */
    public static final class Step {
        public final long tick;
        /** Which of the tick's physics steps, from 0. */
        public final int index;
        /** Its speed before the sweep, in blocks a second. */
        public final double speed;
        /** Its speed once the sweep was done, what the step moves it by (times its share), in blocks a second; NaN until then. */
        public double after = Double.NaN;
        /** Whether it was fast enough to be swept itself; a slow ship's step is kept only when a fast one pushed it. */
        public boolean fast;
        public int worldBoxes;
        public int shipBoxes;
        public int passes;
        /** Meetings that changed nothing: moving apart, not gaining on it, or already slowed for it. */
        public int unchanged;
        public double share = 1.0;
        public long micros;
        public final List<Event> events = new ArrayList<>();
        /** What was held back for the step, given back after it, and what a contact in the step took of it, in blocks a second. */
        public double held;
        public double given;
        public double took;
        /** Its passes ran out while a stop still changed something: what was left went into Sable's step unswept. */
        public boolean ranOut;
        /** How long the physics step was, in seconds, and the furthest a part may go in one that is safe, in blocks; NaN until the sweep took it. */
        public double seconds = Double.NaN;
        public double safeStep;
        /** Its spin before the sweep, in radians a second, and how far its furthest block is from its centre of mass, in blocks. */
        public double spin;
        public double reach;
        /** Whether {@link #reach} was measured from its own boxes, and not taken from its box in the world, which can be the square root of 3 too far. */
        public boolean reachMeasured;
        /** How many boxes its blocks make, and how many pieces they were cut into for the sweep (a turning ship's boxes are cut fine). */
        public int ownBoxes;
        public int pieces;

        public Step(long tick, int index, double speed) {
            this.tick = tick;
            this.index = index;
            this.speed = speed;
        }

        /** Whether the sweep took this step and left why: a slow ship's step that only a fast one pushed has no reason of its own. */
        public boolean explained() {
            return fast && !Double.isNaN(seconds);
        }

        /** Its speed alone, at the start of the step, took a part further than the safe step. */
        public boolean bySpeed() {
            return explained() && speed * seconds > safeStep;
        }

        /** Its speed alone did not, but its spin, carrying its furthest block round, did. */
        public boolean byTurnAlone() {
            return explained() && !bySpeed() && (speed + spin * reach) * seconds > safeStep;
        }

        /** Neither did at the start: a stop earlier in the step changed its speed, and then it was swept. */
        public boolean afterAStop() {
            return explained() && !bySpeed() && !byTurnAlone();
        }

        /** Why this step was swept, from what the ship was doing at its start; null when the sweep left no reason ({@link #explained}). */
        public String why() {
            if (!explained()) {
                return null;
            }
            double turning = spin * reach;
            String furthest = String.format(Locale.ROOT, "%.1f blocks%s", reach, reachMeasured ? "" : " at most");
            String reason;
            if (bySpeed()) {
                reason = String.format(Locale.ROOT, "fast by its speed: %.1f b/s goes %.2f blocks a step, past the %.2f that is safe", speed, speed * seconds,
                        safeStep);
                if (turning > 0.05) {
                    reason += String.format(Locale.ROOT, "; its spin %.2f rad/s at a reach of %s adds up to %.1f b/s at its furthest block", spin, furthest, turning);
                }
            } else if (byTurnAlone()) {
                reason = String.format(Locale.ROOT, "fast by its turn alone: its speed %.1f b/s goes %.2f blocks a step, under the %.2f that is safe, but its spin "
                                + "%.2f rad/s at a reach of %s moves its furthest block %.1f b/s, %.2f blocks a step with its speed", speed, speed * seconds,
                        safeStep, spin, furthest, turning, (speed + turning) * seconds);
            } else {
                reason = String.format(Locale.ROOT, "swept after a stop changed its speed: it set out at %.1f b/s and turned its furthest block %.1f b/s, "
                        + "%.2f blocks a step, under the %.2f that is safe", speed, turning, (speed + turning) * seconds, safeStep);
            }
            return reason + String.format(Locale.ROOT, "; its %d %s swept as %d %s", ownBoxes, ownBoxes == 1 ? "box is" : "boxes are", pieces,
                    pieces == 1 ? "piece" : "pieces");
        }

        /** Nothing met and nothing pushed: a sweep through open space. */
        public boolean quiet() {
            return events.isEmpty() && held == 0.0 && !ranOut;
        }
    }

    private final Deque<Step> steps = new ArrayDeque<>();

    public void record(Step step) {
        steps.addLast(step);
        while (steps.size() > STEPS) {
            steps.removeFirst();
        }
    }

    public List<Step> steps() {
        return List.copyOf(steps);
    }

    /** The whole trace as lines, for chat and the log: a run of quiet steps is one line. */
    public List<String> lines(String name, int stepsPerTick) {
        List<String> lines = new ArrayList<>();
        if (steps.isEmpty()) {
            lines.add("Sweep of " + name + ": no fast step kept, nor any push from a fast ship");
            return lines;
        }
        Step first = steps.peekFirst();
        Step last = steps.peekLast();
        lines.add(String.format(Locale.ROOT, "Sweep of %s: %d steps kept, from %s to %s, Sable %d steps a tick", name, steps.size(), when(first),
                when(last), stepsPerTick));
        String why = whyLine();
        if (why != null) {
            lines.add(why);
        }
        List<Step> quiet = new ArrayList<>();
        for (Step step : steps) {
            if (step.quiet()) {
                quiet.add(step);
                continue;
            }
            quietLine(quiet, lines);
            lines.add(line(step));
        }
        quietLine(quiet, lines);
        lines.add(totals());
        return lines;
    }

    /**
     * Why the ship is swept at all (the owner's idea n1116z-debug-sweep-why): the reason of its last fast step, and how many of the fast steps
     * kept were fast by their speed, by their turn alone, or only after a stop. A ring spun for gravity says "by its turn alone" on every step.
     * Null when no kept step left a reason.
     */
    private String whyLine() {
        Step last = null;
        int bySpeed = 0;
        int byTurn = 0;
        int afterStop = 0;
        for (Step step : steps) {
            if (!step.explained()) {
                continue;
            }
            last = step;
            if (step.bySpeed()) {
                bySpeed++;
            } else if (step.byTurnAlone()) {
                byTurn++;
            } else {
                afterStop++;
            }
        }
        if (last == null) {
            return null;
        }
        return String.format(Locale.ROOT, "  Why it is swept (%s): %s; of the %d fast steps kept, %d fast by speed, %d by turn alone, %d only after a stop",
                when(last), last.why(), bySpeed + byTurn + afterStop, bySpeed, byTurn, afterStop);
    }

    /** Counts over the kept steps. */
    public String totals() {
        int slowed = 0;
        int stopped = 0;
        int pushed = 0;
        int turned = 0;
        int unchanged = 0;
        int passes = 0;
        int fast = 0;
        long micros = 0;
        double least = 1.0;
        double given = 0.0;
        double took = 0.0;
        int ranOut = 0;
        for (Step step : steps) {
            ranOut += step.ranOut ? 1 : 0;
            for (Event event : step.events) {
                switch (event) {
                    case Slowed s -> slowed++;
                    case Stopped s -> stopped++;
                    case Pushed p -> pushed++;
                    case Turned t -> turned++;
                }
            }
            unchanged += step.unchanged;
            passes = Math.max(passes, step.passes);
            if (step.fast) {
                fast++;
                micros += step.micros;
            }
            least = Math.min(least, step.share);
            given += step.given;
            took += step.took;
        }
        return String.format(Locale.ROOT, "In all: %d fast, slowed %d (to %.3f of a step at least), stopped %d, pushed %d, %d met with no change, "
                        + "passes up to %d, %.0f µs a fast step; given back %.1f b/s, a contact took %.1f", fast, slowed, least, stopped, pushed, unchanged,
                passes, fast == 0 ? 0.0 : (double) micros / fast, given, took) + (ranOut > 0 ? "; RAN OUT of passes in " + ranOut + " steps" : "")
                + (turned > 0 ? "; " + turned + " turn " + (turned == 1 ? "stop" : "stops") : "");
    }

    private static void quietLine(List<Step> quiet, List<String> lines) {
        if (quiet.isEmpty()) {
            return;
        }
        double low = Double.MAX_VALUE;
        double high = 0.0;
        int passes = 0;
        for (Step step : quiet) {
            low = Math.min(low, step.speed);
            high = Math.max(high, step.speed);
            passes = Math.max(passes, step.passes);
        }
        String speeds = high - low < 0.05 ? String.format(Locale.ROOT, "%.1f", high) : String.format(Locale.ROOT, "%.1f to %.1f", low, high);
        lines.add(String.format(Locale.ROOT, "  %s%s: %d %s, nothing met, %s b/s, %d %s", when(quiet.get(0)),
                quiet.size() == 1 ? "" : " to " + when(quiet.get(quiet.size() - 1)), quiet.size(), quiet.size() == 1 ? "step" : "steps", speeds,
                passes, passes == 1 ? "pass" : "passes"));
        quiet.clear();
    }

    private static String line(Step step) {
        StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "  %s: %.1f b/s%s", when(step), step.speed, step.fast
                ? String.format(Locale.ROOT, ", %d %s near (%d of ships)", step.worldBoxes + step.shipBoxes, step.worldBoxes + step.shipBoxes == 1 ? "box" : "boxes",
                step.shipBoxes) : ", not fast"));
        for (Event event : step.events) {
            line.append("; ").append(switch (event) {
                case Slowed s -> String.format(Locale.ROOT, "pass %d met %s %.2f through, goes %.3f of its step", s.pass(), s.with(), s.time(), s.share());
                case Stopped s -> String.format(Locale.ROOT, "pass %d stopped against %s, closing %.1f, lost %.1f", s.pass(), s.with(), s.closing(), s.taken());
                case Pushed p -> String.format(Locale.ROOT, "pass %d pushed by %s, %.1f", p.pass(), p.by(), p.given());
                case Turned t -> turned(t);
            });
        }
        if (step.unchanged > 0) {
            line.append("; ").append(step.unchanged).append(" met with no change");
        }
        if (step.fast) {
            line.append(String.format(Locale.ROOT, "; %d %s, %d µs", step.passes, step.passes == 1 ? "pass" : "passes", step.micros));
        }
        if (step.ranOut) {
            line.append("; RAN OUT of passes still changing");
        }
        if (!Double.isNaN(step.after) && Math.abs(step.after - step.speed) > 1.0E-3) {
            line.append(String.format(Locale.ROOT, "; set out at %.1f", step.after));
        }
        if (step.held > 0.0) {
            line.append(String.format(Locale.ROOT, "; after: %.1f held back, %.1f given back, a contact took %.1f", step.held, step.given, step.took));
        }
        return line.toString();
    }

    /** A turn stop: the change of spin about each world axis in degrees a second, the energy before and after, and which way it was done. */
    private static String turned(Turned t) {
        String energy = Double.isNaN(t.energyBefore()) || Double.isNaN(t.energyAfter()) ? ""
                : String.format(Locale.ROOT, ", turning energy %.1f to %.1f", t.energyBefore(), t.energyAfter());
        return String.format(Locale.ROOT, "pass %d turn-stopped against %s, closing %.1f, spin changed by x %.1f, y %.1f, z %.1f °/s%s; %s, its furthest block "
                        + "swung %.1f b/s: %s, %s", t.pass(), t.with(), t.closing(), Math.toDegrees(t.x()), Math.toDegrees(t.y()), Math.toDegrees(t.z()),
                energy, t.weighed() ? "weighed by its inertia (the smallest change would have added energy)" : "the smallest change of spin", t.swing(),
                t.again() ? "looked at again" : "settled", t.crash() ? "counts as a turn stop for the crash" : "under the crash's gate");
    }

    private static String when(Step step) {
        return "tick " + step.tick + "." + step.index;
    }
}
