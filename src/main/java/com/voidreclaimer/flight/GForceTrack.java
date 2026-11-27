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
     * it: a change of 16 blocks a tick in one tick is 200 g, far past the limit at once. A body may fly as fast as it likes; only the change
     * counts. The cost: a seated or held body in a ship that stops from over 320 blocks a second in one tick reads nothing for it, and a
     * teleport shorter than this that leaves its frame alone reads as flight (a {@code /tp} of a ship; a vessel's jump says so itself,
     * {@link #carried}).
     */
    public static final double JUMP = 16.0;
    /** How many ticks a landing reads over ({@link #land}). */
    public static final int LANDING = 2;
    /** How long the peak is kept, in ticks: 5 s. */
    public static final int PEAK_TICKS = 100;

    @Nullable
    private Vec3 last;
    @Nullable
    private Vec3 velocity;
    @Nullable
    private Object frame;
    private double pending;
    private double heard;
    private double heardPeak;
    private boolean heardSince;
    private double reading;
    private double motion;
    private double load;
    private double owed;
    private double peak;
    private int peakAge;
    private boolean measured;
    private int landing;
    @Nullable
    private Object told;
    private long stepped = Long.MIN_VALUE;
    private long carriedUntil = Long.MIN_VALUE;

    /**
     * Starts the track again, keeping the load, when what the body moves in has changed since the last tick: its level, the seat it rides or
     * the hold it is in. A body that sits down is moved to the seat at once, and that is no acceleration.
     */
    public void within(@Nullable Object now) {
        if (!Objects.equals(frame, now)) {
            frame = now;
            last = null;
            velocity = null;
            heard = 0.0;
            heardPeak = 0.0;
            heardSince = false;
        }
    }

    /**
     * The body was moved by no flight (a teleport: an Enderman's or a Shulker's hop, a command, an Ender Pearl; or moves that came
     * bunched): the next tick starts the track again from where it is, keeping the load, as a move past {@link #JUMP} does. A hop shorter
     * than that would read as flight: 8 blocks in a tick is 100 g.
     */
    public void jumped() {
        last = null;
        velocity = null;
    }

    /**
     * Notes the game time {@code now} of the step about to be taken: the track starts again ({@link #jumped}) when it is not the tick after
     * the last step's, since where the body was each tick is all it reads speed from. A passenger whose seat was not ticked (a ship that ran
     * past the loaded chunks) is still carried, and its next step would read the ticks it missed as one. Steps within one tick (the tests)
     * count as one tick apart.
     */
    public void at(long now) {
        if (stepped != Long.MIN_VALUE && (now < stepped || now - stepped > 1L)) {
            jumped();
        }
        if (now <= carriedUntil) {
            jumped();
        }
        stepped = now;
    }

    /**
     * What the body is aboard was moved by no flight (a vessel's jump), and the body with it or just after: every step up to the game time
     * {@code until} starts the track again ({@link #jumped}), so the move reads as nothing whichever of those ticks it reaches the body in.
     * One seated or held aboard is carried by its vessel a tick or two after the vessel itself is moved.
     */
    public void carried(long until) {
        carriedUntil = until;
        jumped();
    }

    /**
     * The body landed this tick: a mob's fall, which vanilla charges for (G-force, step 3b). {@link #landed} says so for {@link #LANDING}
     * asks, one a tick: read from where the body is each tick, a landing's stop comes over two, the tick it lands in moving it part of the
     * way and the next not at all.
     */
    public void land() {
        landing = LANDING;
    }

    /** Whether the body landed this tick or the tick before ({@link #land}), counting this ask as one tick. */
    public boolean landed() {
        if (landing <= 0) {
            return false;
        }
        landing--;
        return true;
    }

    /** A crash this tick, in g ({@link GForce#impact}): this tick reads at least that. */
    public void impact(double g) {
        if (Double.isFinite(g) && g > pending) {
            pending = g;
        }
    }

    /**
     * What the body's own client read, in g, for a body this side does not move (G-force, step 2b). Each tick it is not measured here
     * reads the highest heard since the tick before, so a spike that came with a later word in one tick still counts once, or the last
     * word when none came since: a client speaks only on a change. A value that is not a number, or is below 0, is heard as 0. Forgotten
     * when its frame changes ({@link #within}) and when it is measured here.
     */
    public void hear(double g) {
        heard = Double.isFinite(g) && g > 0.0 ? g : 0.0;
        heardPeak = heardSince ? Math.max(heardPeak, heard) : heard;
        heardSince = true;
    }

    /**
     * One tick. {@code position} is where the body is now, or null when this side does not move it (a body its own client flies), which
     * then reads what its client said ({@link #hear}) and its crashes. {@code pull} is what gravity pulled it by this tick ({@link GForce#reading}); {@code rise} and
     * {@code fall} are the load's shares ({@link GForce#share}). The first two ticks of a track have no change of speed to read yet.
     */
    public void step(@Nullable Vec3 position, Vec3 pull, double rise, double fall) {
        double now = 0.0;
        measured = position != null;
        if (position == null) {
            last = null;
            velocity = null;
            now = heardSince ? heardPeak : heard;
            heardSince = false;
        } else {
            heard = 0.0;
            heardPeak = 0.0;
            heardSince = false;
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
        motion = now;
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

    /**
     * Whether {@code state} is news to the body's HUD (G-force, step 4), noting it as told when it is: the server tells a player's HUD only of
     * a change. Kept through a new frame, since the client still shows the last word; a new body starts with a new track, so nothing told.
     */
    public boolean tell(Object state) {
        if (state.equals(told)) {
            return false;
        }
        told = state;
        return true;
    }

    /** This tick's reading, in g. */
    public double reading() {
        return reading;
    }

    /**
     * This tick's reading from how the body moved, in g, leaving out its crashes: the harm reads it against the instant limit, and a crash
     * is harmed through BodyCrash's own rule (G-force, step 3c), so a hit is not charged twice.
     */
    public double motion() {
        return motion;
    }

    /**
     * Adds {@code share} to the harm owed to the body's health (G-force, step 3) and says what is owed now: a held load harms it a little
     * each tick, too little to hurt alone, so it is gathered here until it is. A share that is not a number, or is 0 or less, adds nothing.
     */
    public double owe(double share) {
        if (Double.isFinite(share) && share > 0.0) {
            owed += share;
        }
        return owed;
    }

    /** The owed harm was taken. */
    public void paid() {
        owed = 0.0;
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

    /** Whether the last tick was measured here, from where the body was, rather than from what its client said and its crashes. */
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
                measured ? "Measured here, from where it is each tick" : "Its own client flies it and measures it; its crashes are added here");
    }
}
