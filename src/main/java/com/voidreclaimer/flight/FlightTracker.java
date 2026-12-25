package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.BodyHeading;
import java.util.ArrayDeque;
import net.minecraft.world.phys.Vec3;

/** Server-side ring of a player's recent positions, one per tick, used by the speed check. */
public final class FlightTracker {
    private final ArrayDeque<Vec3> positions = new ArrayDeque<>();
    /** The top speed the server gave the body at each of {@link #positions}, blocks a tick (NaN: not noted). */
    private final ArrayDeque<Double> tops = new ArrayDeque<>();
    private double lastSpeed;
    /** How far ships have carried this body. The positions here have it taken off, so a body keeping up with a ship is judged by its own speed. */
    private Vec3 carried = Vec3.ZERO;
    /**
     * The speed of the vessel the body last flew relative to, blocks a tick, kept after its frame goes ({@link ShipFrame}: out of range, or the
     * vessel gone) while the body drifts on at it. The server's copy of a vessel is ahead of its client's by the network's delay, so the
     * server drops a frame first, and a client still flying in it goes on at the vessel's speed: judged in the world, that is many times its
     * top speed. So the drift goes on carrying the body as its frame did, with no time limit, until the body slows off it ({@link #leftDrift}:
     * its client dropped the frame too and keeps no more than its top speed, or it hit something or was held), a new frame comes, or the
     * tracker is cleared (a teleport, a pull back, thrusters off). Never set for a body that flew in no frame.
     */
    private Vec3 drift = Vec3.ZERO;
    private boolean framed;
    /** How many ticks the body has gone on at {@link #drift} out of a frame: {@code debug speedcheck}'s carry line. */
    private int driftTicks;
    /** Where the body's boxes were last clear of everything, and what body that was: a different one proves nothing about this place. */
    private Vec3 clearAt;
    private Chassis clearChassis;
    private int deepTicks;
    /** The view at the last tick a big body was pointing along it. */
    private BodyHeading settled;
    /** What the speed check has made of this player since the tracker began: {@link #clear()} forgets the window, not this. */
    private final SpeedCheckStats stats = new SpeedCheckStats();
    /**
     * Where the player was at each of the last few ticks, thrusters or not and a ship's carrying included: what {@link #motion} is read
     * from. {@link #clear()} keeps it, as it runs each tick off thrusters; a teleport forgets it.
     */
    private final ArrayDeque<Vec3> seen = new ArrayDeque<>();
    private static final int SEEN_TICKS = 5;
    /** The same over the speed check's second, for what is read beside a moving ship ({@link #second}). */
    private final ArrayDeque<Vec3> seenLong = new ArrayDeque<>();
    /** How many ticks on end the thrust-down key has been held, and how the body moved as it went down ({@link #thrustDown}). */
    private int downTicks;
    private Moved atDown = Moved.NONE;

    /**
     * How a body moved, blocks a tick in the world: {@code lately} over the last few ticks up to where it is now, and {@code second} over the last
     * second. A client's moves come in bunches, and beside a fast ship each carries the ship's speed: one move early or late is a quarter of that speed
     * in the first, and a twentieth in the other.
     */
    record Moved(Vec3 lately, Vec3 second) {
        static final Moved NONE = new Moved(Vec3.ZERO, Vec3.ZERO);
    }
    /** How many of relief's looks in a row found the body only behind its ship ({@code BodyHarm.behind}); {@link #clear} keeps it. */
    private int behindLooks;
    /** Whether the click being told round now is a flying wrench's sneaking one ({@link WrenchInFlight}). */
    boolean wrenchSneaks;

    public SpeedCheckStats stats() {
        return stats;
    }

    /** {@code position} as this tracker keeps it, with this tick's {@code shipSpeed} added to what the body was carried. */
    Vec3 inFrame(Vec3 position, Vec3 shipSpeed) {
        carried = carried.add(shipSpeed);
        return position.subtract(carried);
    }

    /**
     * What carries the body this tick, blocks a tick: the frame's {@code frameSpeed} while it flies in a vessel's frame ({@code framed}),
     * else the drift kept from the last frame (zero with none). Out of a frame, the drift ends on any tick the body goes no faster than its
     * own {@code top} in the world ({@link #motion}, over two ticks seen at least, with {@link #DRIFT_END_SLACK}): judged in the world from
     * then on is right, and a drift kept past it read a body going its top speed back against a slow deck's way as too fast, and a parked
     * body as moving at the drift. Only the window restarts then ({@link #restartWindow}), as its places were taken in the drift's frame.
     */
    Vec3 carry(boolean framed, Vec3 frameSpeed, double top) {
        this.framed = framed;
        if (framed) {
            drift = frameSpeed;
            driftTicks = 0;
        } else if (drift.lengthSqr() > 0.0 && seen.size() >= 2 && motion().length() <= top * DRIFT_END_SLACK) {
            drift = Vec3.ZERO;
            driftTicks = 0;
            restartWindow();
        } else if (drift.lengthSqr() > 0.0) {
            driftTicks++;
        }
        return drift;
    }

    /** What the check carried the body by at its last tick, blocks a tick ({@link #carry}): a frame's speed, the kept drift, or nothing. */
    public Vec3 lastCarry() {
        return drift;
    }

    /** How far over its top speed a body may go in the world and still end its drift: a client capped to its top reads a little over it. */
    static final double DRIFT_END_SLACK = 1.1;

    /** Forgets the speed check's window of places, and nothing else {@link #clear()} forgets. */
    private void restartWindow() {
        positions.clear();
        tops.clear();
    }

    /** Whether the body has slowed off the drift kept from its last frame: not in a frame, and {@link #leftDrift(Vec3, Vec3, double)}. */
    boolean leftDrift(double top) {
        return !framed && leftDrift(motion(), drift, top);
    }

    /**
     * Whether a body going {@code motion} in the world (blocks a tick, {@link #motion}) has slowed off a {@code drift}: it goes slower than
     * the drift by more than its own {@code top} speed. Going faster, or as fast another way, is not leaving it. Pure.
     */
    static boolean leftDrift(Vec3 motion, Vec3 drift, double top) {
        return motion.length() + top < drift.length();
    }

    /** How fast the body has gone on average to {@code position}, as this tracker keeps it, or 0 if that is under {@code stopped}. */
    double steadySpeed(Vec3 position, double stopped) {
        double speed = positions.isEmpty() ? 0.0 : positions.peekFirst().distanceTo(position) / positions.size();
        return speed < stopped ? 0.0 : speed;
    }

    /** The place in the world of {@code kept}, a position as this tracker keeps it. */
    Vec3 inWorld(Vec3 kept) {
        return kept.add(carried);
    }

    /** Records this tick's position, dropping the oldest beyond {@code window} entries. */
    public void record(Vec3 position, int window) {
        record(position, Double.NaN, window);
    }

    /** Records this tick's position and the body's top speed there ({@code top}, blocks a tick), dropping the oldest beyond {@code window}. */
    public void record(Vec3 position, double top, int window) {
        positions.addLast(position);
        tops.addLast(top);
        while (positions.size() > window) {
            positions.removeFirst();
            tops.removeFirst();
        }
    }

    /**
     * The highest top speed noted over the positions kept, blocks a tick, or 0 with none noted: a body's top can fall within the window
     * (leaving a big rock's field it eases off, {@code Handling}), and the distance it went was flown under the higher ones.
     */
    double mostTop() {
        double most = 0.0;
        for (double top : tops) {
            if (top > most) {
                most = top;
            }
        }
        return most;
    }

    /** Notes whether the thrust-down key is held this tick, by a body at {@code position}, before {@link #saw} notes the first move it made. */
    void thrustDown(boolean held, Vec3 position) {
        if (held && downTicks == 0) {
            atDown = moved(position);
        }
        downTicks = held ? downTicks + 1 : 0;
    }

    /** How many ticks on end the thrust-down key has been held, by the last tick noted. */
    int downTicks() {
        return downTicks;
    }

    /** How the body moved when the thrust-down key was last pressed. */
    Moved atDown() {
        return atDown;
    }

    /**
     * How the body has moved to {@code position}, where it is now. A client that stalled sends all its moves at once, and a click with them: the jump they
     * make counts, though no tick has seen it yet.
     */
    Moved moved(Vec3 position) {
        Vec3 lately = seen.isEmpty() ? Vec3.ZERO : position.subtract(seen.peekFirst()).scale(1.0 / Math.max(1, seen.size() - 1));
        Vec3 second = seenLong.size() < 2 ? Vec3.ZERO : seenLong.peekLast().subtract(seenLong.peekFirst()).scale(1.0 / (seenLong.size() - 1));
        return new Moved(lately, second);
    }

    /** Notes where the player is this tick, flying or not. */
    void saw(Vec3 position) {
        seen.addLast(position);
        while (seen.size() > SEEN_TICKS) {
            seen.removeFirst();
        }
        seenLong.addLast(position);
        while (seenLong.size() > ServerFlightHandler.WINDOW_TICKS + 1) {
            seenLong.removeFirst();
        }
    }

    /** Where the player was seen last, a tick ago until {@link #saw} notes this tick: null when not seen since a teleport. */
    @javax.annotation.Nullable
    Vec3 lastSeen() {
        return seen.peekLast();
    }

    /** Forgets where the player was seen: a teleport is not a move. */
    void forgetSeen() {
        seen.clear();
        seenLong.clear();
    }

    /**
     * How far the player went a tick, in the world, on average over the last few ticks (a client's moves can come in bunches): zero until two
     * ticks are seen. What a dock reads the speed against the frame from ({@code link.Docks}).
     */
    public Vec3 motion() {
        return seen.size() < 2 ? Vec3.ZERO : seen.peekLast().subtract(seen.peekFirst()).scale(1.0 / (seen.size() - 1));
    }

    /**
     * Where the player was in the middle of the ticks {@link #motion} is read over: half way between the first and last places, where that
     * average speed belongs (on a curve, pairing it with the place now turns it back by the curve's turn over half the window); null until
     * two ticks are seen.
     */
    @javax.annotation.Nullable
    public Vec3 motionMiddle() {
        return seen.size() < 2 ? null : seen.peekFirst().add(seen.peekLast()).scale(0.5);
    }

    public int size() {
        return positions.size();
    }

    Vec3 oldest() {
        return positions.peekFirst();
    }

    /** Position recorded on the previous tick, or null. */
    Vec3 latest() {
        return positions.peekLast();
    }

    /** Blocks moved on the last tracked tick (0 when not under thruster flight); used for dust scooping. */
    public double lastSpeed() {
        return lastSpeed;
    }

    void setLastSpeed(double speed) {
        lastSpeed = speed;
    }

    void settle(BodyHeading view) {
        settled = view;
    }

    /** Where the body pointed before it started lagging its view, or {@code otherwise} if it hasn't been flying. */
    public BodyHeading settled(BodyHeading otherwise) {
        return settled == null ? otherwise : settled;
    }

    /** The body's boxes are clear of everything here. */
    void clearOfBlocks(Vec3 position, Chassis chassis) {
        clearAt = position;
        clearChassis = chassis;
        deepTicks = 0;
    }

    /** Counts a body's time deep in something from nothing again, with where it was last clear kept: it is looked at again after the same wait. */
    void restartDeep() {
        deepTicks = 0;
    }

    /** Counts {@code ticks} more of a body deep in something. Returns how long that has lasted, in ticks. */
    int deepFor(int ticks) {
        deepTicks += ticks;
        return deepTicks;
    }

    /** Where the body was last clear, or null if this {@code chassis} hasn't been: nothing says a body fitted in a tunnel got in by cheating. */
    Vec3 lastClear(Chassis chassis) {
        return chassis.equals(clearChassis) ? clearAt : null;
    }

    /** Counts one of relief's looks: the looks in a row that found the body only behind its ship, this one included, or 0 when it is not. */
    public int behindLooks(boolean behind) {
        behindLooks = behind ? behindLooks + 1 : 0;
        return behindLooks;
    }

    /** The count {@link #behindLooks(boolean)} keeps, not counting a look. */
    public int behindLooks() {
        return behindLooks;
    }

    public void clear() {
        positions.clear();
        tops.clear();
        lastSpeed = 0.0;
        clearAt = null;
        clearChassis = null;
        deepTicks = 0;
        settled = null;
        drift = Vec3.ZERO;
    }

    /** {@code debug speedcheck}'s line on what the check takes off the body's moves now: a vessel's frame, a kept drift, or nothing. */
    public String carryLine() {
        return carryLine(framed, drift, driftTicks);
    }

    /** The carry line for a body {@code framed} or not, carried at {@code carry} blocks a tick, out of a frame for {@code driftTicks}. Pure. */
    static String carryLine(boolean framed, Vec3 carry, int driftTicks) {
        double bps = carry.length() * 20.0;
        if (framed) {
            return bps > 0.0 ? String.format(java.util.Locale.ROOT, "  carried by: a vessel's frame, %.1f b/s", bps)
                    : "  carried by: a vessel's frame, at rest";
        }
        if (bps > 0.0) {
            return String.format(java.util.Locale.ROOT, "  carried by: the drift kept from a lost frame, %.1f b/s, for %.1f s (it ends once the body"
                    + " goes no faster than its top in the world, or slows off it)", bps, driftTicks / 20.0);
        }
        return "  carried by: nothing (judged in the world)";
    }
}
