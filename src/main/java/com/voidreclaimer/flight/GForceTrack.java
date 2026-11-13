package com.voidreclaimer.flight;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * One body's G-force over time (G-force, step 2: the meter): this tick's reading, the held load and the recent peak, from where the body
 * was each tick and from its crashes. {@code GForceMeter} keeps one for each entity that feels G-force, and never saves it: the load
 * cools in seconds, so a reload that starts it at 0 loses nothing. Pure, so it is unit tested.
 */
public final class GForceTrack {
    /**
     * A move that differs from the tick before's by more than this, in blocks, is a teleport and not flight, and the track starts again from
     * it: a change of 16 blocks a tick in one tick is 200 g, far past the limit at once, so nothing that flies or crashes is lost by it. A
     * body may fly as fast as it likes; only the change counts.
     */
    public static final double JUMP = 16.0;
    /** How long the peak is kept, in ticks: 5 s. */
    public static final int PEAK_TICKS = 100;

    @Nullable
    private Vec3 last;
    @Nullable
    private Vec3 velocity;
    @Nullable
    private Object frame;
    private double pending;
    private double reading;
    private double load;
    private double peak;
    private int peakAge;
    private boolean measured;

    /**
     * Starts the track again, keeping the load, when what the body moves in has changed since the last tick: its level, the seat it rides or
     * the hold it is in. A body that sits down is moved to the seat at once, and that is no acceleration.
     */
    public void within(@Nullable Object now) {
        if (!Objects.equals(frame, now)) {
            frame = now;
            last = null;
            velocity = null;
        }
    }

    /** A crash this tick, in g ({@link GForce#impact}): this tick reads at least that. */
    public void impact(double g) {
        if (Double.isFinite(g) && g > pending) {
            pending = g;
        }
    }

    /**
     * One tick. {@code position} is where the body is now, or null when this side does not move it (a body its own client flies), which
     * then reads only its crashes. {@code pull} is what gravity pulled it by this tick ({@link GForce#reading}); {@code rise} and
     * {@code fall} are the load's shares ({@link GForce#share}). The first two ticks of a track have no change of speed to read yet.
     */
    public void step(@Nullable Vec3 position, Vec3 pull, double rise, double fall) {
        double now = 0.0;
        measured = position != null;
        if (position == null) {
            last = null;
            velocity = null;
        } else {
            Vec3 moved = last == null ? null : position.subtract(last);
            if (moved != null && velocity != null && !(moved.distanceToSqr(velocity) <= JUMP * JUMP)) {
                moved = null;
                velocity = null;
            }
            if (moved != null && velocity != null) {
                double read = GForce.reading(velocity, moved, pull);
                now = Double.isFinite(read) ? read : 0.0;
            }
            velocity = moved;
            last = position;
        }
        reading = Math.max(now, pending);
        pending = 0.0;
        load = GForce.load(load, reading, rise, fall);
        if (reading >= peak) {
            peak = reading;
            peakAge = 0;
        } else if (++peakAge > PEAK_TICKS) {
            peak = reading;
            peakAge = 0;
        }
    }

    /** This tick's reading, in g. */
    public double reading() {
        return reading;
    }

    /** The held load, in g: the reading followed slowly, like heat. */
    public double load() {
        return load;
    }

    /** The highest reading of about the last {@link #PEAK_TICKS} ticks, in g. */
    public double peak() {
        return peak;
    }

    /** How many ticks ago the peak was read. */
    public int peakAge() {
        return peakAge;
    }

    /** Whether the last tick was measured from where the body was, rather than from its crashes alone. */
    public boolean measured() {
        return measured;
    }

    /** The lines of {@code debug gforce}: the reading, the load against the two limits, the peak, and how long this reading takes to the held limit. */
    public List<String> lines(String name, double heldLimit, double instantLimit, double rise) {
        double ticks = GForce.ticksToReach(reading, heldLimit, rise);
        String reach = Double.isInfinite(ticks) ? "never" : String.format(Locale.ROOT, "in %.1f s from rest", ticks / 20.0);
        return List.of(
                String.format(Locale.ROOT, "G-force of %s: %.2f g now, load %.2f g (held limit %.1f g, at once %.1f g)", name, reading, load, heldLimit,
                        instantLimit),
                String.format(Locale.ROOT, "Peak %.2f g, %d ticks ago; this reading reaches the held limit %s", peak, peakAge, reach),
                measured ? "Measured here, from where it is each tick" : "Its own client flies it: crashes only, until its client measures it");
    }
}
