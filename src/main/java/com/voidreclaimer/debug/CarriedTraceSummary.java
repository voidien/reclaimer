package com.voidreclaimer.debug;

import java.util.Locale;

/**
 * What one carried trace ({@link CarriedTrace}) saw, summed tick by tick for {@code /vrclient carriedtrace} and the trace's last log
 * line (carried-trace-switch, 2026-12-14): how many ticks it ran and how many of them the frame coasted, the body's offset from the hull's
 * middle at the first tick and the last, and how far that offset strayed from the first, the most while the frame coasted and the most
 * after. A carried guest that stays put aboard keeps its offset; a coast that lets it slide shows as the coast's drift. Pure logic: no
 * game state, so a unit test can feed it.
 */
public final class CarriedTraceSummary {
    private int ticks;
    private int coastTicks;
    private int noShip;
    private double[] first;
    private double[] last;
    private double coastDrift;
    private double afterDrift;
    private double maxSpeed;

    /**
     * One traced tick: {@code rel} the body's offset from the hull's middle (null when this side has no copy of the ship), whether the
     * frame still coasted, and the frame's speed in blocks a second.
     */
    public void add(double[] rel, boolean coasting, double frameSpeed) {
        ticks++;
        if (coasting) {
            coastTicks++;
        }
        maxSpeed = Math.max(maxSpeed, frameSpeed);
        if (rel == null) {
            noShip++;
            return;
        }
        if (first == null) {
            first = rel.clone();
        }
        last = rel.clone();
        double drift = Math.sqrt(sq(rel[0] - first[0]) + sq(rel[1] - first[1]) + sq(rel[2] - first[2]));
        if (coasting) {
            coastDrift = Math.max(coastDrift, drift);
        } else {
            afterDrift = Math.max(afterDrift, drift);
        }
    }

    public int ticks() {
        return ticks;
    }

    public int coastTicks() {
        return coastTicks;
    }

    /** The most the offset from the hull's middle strayed from the first tick's while the frame coasted, in blocks. */
    public double coastDrift() {
        return coastDrift;
    }

    /** The same after the coast ended. */
    public double afterDrift() {
        return afterDrift;
    }

    /** One line: ticks, coast ticks, the offsets first and last, the drifts and the top frame speed. */
    public String line() {
        if (ticks == 0) {
            return "no tick traced";
        }
        return String.format(Locale.ROOT, "%d ticks (%d coasting%s), offset from the hull's middle %s to %s, drift %.3f b in the coast, %.3f b after, frame up to %.2f b/s",
                ticks, coastTicks, noShip == 0 ? "" : ", " + noShip + " with no ship", v(first), v(last), coastDrift, afterDrift, maxSpeed);
    }

    private static double sq(double d) {
        return d * d;
    }

    private static String v(double[] v) {
        return v == null ? "-" : String.format(Locale.ROOT, "(%.2f,%.2f,%.2f)", v[0], v[1], v[2]);
    }
}
