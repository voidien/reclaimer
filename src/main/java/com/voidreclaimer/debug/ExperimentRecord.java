package com.voidreclaimer.debug;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/**
 * What an experiment saw ({@link ExperimentRun}): each subject's place and speed, tick by tick, and the lines it reports, with each
 * expectation's verdict. Pure, so its numbers and words are unit-tested.
 */
public final class ExperimentRecord {
    private final Experiment experiment;
    private final String name;
    private final Map<String, Track> tracks = new LinkedHashMap<>();
    private final List<String> notes = new ArrayList<>();

    private static final class Track {
        Vec3 start;
        Vec3 last;
        double lastSpeed;
        double top;
        final List<String> samples = new ArrayList<>();
    }

    public ExperimentRecord(String name, Experiment experiment) {
        this.name = name;
        this.experiment = experiment;
    }

    /** Something to say before the numbers, such as a push whose vessel was not found. */
    public void note(String line) {
        notes.add(line);
    }

    /** {@code subject} ("vessel NAME", "player NAME") at {@code tick} of the watch (0 first), at {@code at} moving at {@code speed} b/s. */
    public void see(String subject, int tick, Vec3 at, double speed) {
        Track track = tracks.computeIfAbsent(subject, key -> new Track());
        if (track.start == null) {
            track.start = at;
        }
        track.last = at;
        track.lastSpeed = speed;
        track.top = Math.max(track.top, speed);
        if (tick % experiment.every() == 0 || tick == experiment.ticks()) {
            track.samples.add("t" + tick + " " + xyz(at) + " " + number(speed));
        }
    }

    /** The value of {@code measure} for {@code subject}, or NaN when it was never seen. */
    public double value(String subject, String measure) {
        Track track = tracks.get(subject);
        if (track == null) {
            return Double.NaN;
        }
        return switch (measure) {
            case "moved" -> track.last.distanceTo(track.start);
            case "speed" -> track.lastSpeed;
            case "top" -> track.top;
            default -> Double.NaN;
        };
    }

    /** How many expectations hold. */
    public int holding() {
        int held = 0;
        for (Experiment.Expect expect : experiment.expects()) {
            held += expect.holds(value(expect.subject(), expect.measure())) ? 1 : 0;
        }
        return held;
    }

    /** The report: a head line, any notes, each subject's numbers and samples, each expectation's verdict and a count. */
    public List<String> lines() {
        List<String> out = new ArrayList<>();
        out.add("Experiment " + name + ": from snapshot " + experiment.snapshot() + ", " + experiment.ticks() + " ticks watched, "
                + tracks.size() + (tracks.size() == 1 ? " thing" : " things") + " seen");
        out.addAll(notes);
        for (Map.Entry<String, Track> entry : tracks.entrySet()) {
            Track track = entry.getValue();
            out.add(entry.getKey() + ": moved " + number(track.last.distanceTo(track.start)) + " blocks, from " + xyz(track.start) + " to "
                    + xyz(track.last) + "; speed " + number(track.lastSpeed) + " b/s at the end, top " + number(track.top));
            out.add("  " + String.join("; ", track.samples));
        }
        for (Experiment.Expect expect : experiment.expects()) {
            double value = value(expect.subject(), expect.measure());
            String verdict = Double.isNaN(value) ? "cannot tell: never seen" : expect.holds(value) ? "holds" : "fails";
            out.add("Expect " + expect.subject() + " " + expect.measure() + " " + number(expect.min()) + " to " + number(expect.max())
                    + (Double.isNaN(value) ? "" : ", was " + number(value)) + ": " + verdict);
        }
        if (!experiment.expects().isEmpty()) {
            out.add(holding() + " of " + experiment.expects().size() + " expectations hold");
        }
        return out;
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String xyz(Vec3 at) {
        return "(" + number(at.x) + ", " + number(at.y) + ", " + number(at.z) + ")";
    }
}
