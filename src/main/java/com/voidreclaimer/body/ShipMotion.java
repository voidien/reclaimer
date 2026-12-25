package com.voidreclaimer.body;

import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * How far a point on a ship goes in a tick, over the last few ticks. A client moves a ship through poses it smooths out, so what one tick's
 * change says is noisy, and a body that kept that speed would drop off a hull it is pushing. This only steadies how a body flies against a
 * hull: what a hit costs is worked out on the server, from the ship's real speed. Each side keeps its own, on its own thread.
 */
public final class ShipMotion {
    private static final int TICKS = 5;
    /**
     * Over how many ticks {@link #speedAt} measures. A body flying with a ship goes by this all the time, and at 60 blocks a second a client's ship
     * jumps by a whole server tick's travel now and then: a window of {@link #TICKS} read that as 12 blocks a second either way.
     */
    private static final int LONG_TICKS = 20;
    /**
     * The fewest poses {@link #speedAt} fits a curve through ({@link #fit}): three quarters of its window. With fewer it takes the plain
     * average, as it always did. On few poses a fit leans hard on the newest one: its weight there is 0.11 with 16 poses and 0.22 with
     * 11, against 0.07 with the full 21 and the 0.2 of the {@link #TICKS} average that read a client's jumps as 12 blocks a second.
     */
    private static final int FIT_POSES = 16;
    /**
     * How many ticks the poses must span before the fit counts whole: from the {@code FIT_POSES - 1} they span when it starts, its share
     * grows by a quarter a tick, so a ship speeding up seen from its first tick is not read 7 ticks of its speeding up faster in one.
     */
    private static final int FIT_SPAN = LONG_TICKS - 2;
    /**
     * How many standard errors the fit's speeding up must stand clear of the way the places scatter round its curve before any of the
     * fit is taken ({@code FIT_FROM}), and from how many it is taken whole ({@code FIT_WHOLE}); between, a share, so the reading does not
     * jump. A client's ship that slips a tick's travel ahead or back and stays there, or runs a tick's travel behind for up to 7 ticks and
     * catches up, stands at most 4.8 clear wherever in the window it happens, at any speed and for a slip of any size, so such a window
     * reads the plain average as it always did. A pose that freezes for 4 ticks or more (a hitch) stands clear, and reads as the dead stop
     * it looks like until it catches up (known issue L154). A ship a black hole speeds up, seen on the server, stands thousands of
     * millions clear.
     */
    private static final double FIT_FROM = 5.0;
    private static final double FIT_WHOLE = 8.0;
    /**
     * How far from a body a ship is kept track of, in blocks. A ship needs {@link #TICKS} of history by the time a box touches it: far enough
     * for a 61-block body's length plus those ticks at the top closing speed.
     */
    private static final double WATCH_REACH = 64.0;
    /**
     * For how many ticks after a client gets a ship its last pose is not believed ({@link #added}). Such a ship starts from the pose it was
     * sent with and catches up to where it is, so its first tick is no speed: one just through a portal read 23 blocks a second while it did
     * 5, and the body floating over its deck was pulled along to within its speed limit of that, 3 blocks down the deck (the two-player run
     * of 2026-12-24).
     */
    static final int FRESH_TICKS = 10;
    private static final ShipMotion CLIENT = new ShipMotion();
    private static final ShipMotion SERVER = new ShipMotion();

    record Seen(long tick, Pose3d pose) {}

    private final Map<UUID, ArrayDeque<Seen>> ships = new HashMap<>();
    /** The game tick each ship came to this side at. By the ship itself: Sable may name it after adding it. */
    private final Map<SubLevelAccess, Long> came = new WeakHashMap<>();

    /** Called when the mod is constructed: a client notes when it gets each ship. The server moves its ships itself, so their last pose holds. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level.isClientSide()) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelAdded(SubLevel ship) {
                        CLIENT.added(ship, level.getGameTime());
                    }
                });
            }
        });
    }

    /** Notes that {@code ship} came to this side at game tick {@code tick}. */
    void added(SubLevelAccess ship, long tick) {
        came.put(ship, tick);
    }

    /** Whether {@code ship} came to this side so lately that its last pose may be where it was sent, not where it was a tick ago. */
    private boolean fresh(SubLevelAccess ship, long tick) {
        Long since = came.get(ship);
        return since != null && tick - since <= FRESH_TICKS;
    }

    static ShipMotion of(Level level) {
        return level.isClientSide ? CLIENT : SERVER;
    }

    /**
     * Notes every ship near {@code body}, every tick and not only once they touch. A body that drops off a hull for a moment would otherwise
     * come back to a ship with no history, whose one-tick change on a client can be nothing, and stop dead on a moving hull: it then falls
     * behind and does the same again, which reads as the ship being tugged in pulses.
     */
    public static void watch(LivingEntity body) {
        Level level = body.level();
        ShipMotion motion = of(level);
        long tick = level.getGameTime();
        motion.forget(tick);
        for (SubLevelAccess ship : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(body.getBoundingBox().inflate(WATCH_REACH)))) {
            motion.see(ship, tick);
        }
    }

    /** How many ticks back this side can see {@code ship}: what {@link #perTick} averages over. */
    public static int history(Level level, SubLevelAccess ship) {
        ArrayDeque<Seen> seen = of(level).ships.get(ship.getUniqueId());
        return seen == null || seen.isEmpty() ? 0 : (int) Math.min(TICKS, seen.peekLast().tick() - seen.peekFirst().tick());
    }

    /**
     * How far the part of {@code ship} at {@code at}, a place in the world, went a tick on average over the last {@link #LONG_TICKS}, or as many as this
     * side has seen: what a body's own average over a second is set against ({@code flight/WrenchInFlight}).
     */
    public static Vec3 secondAt(Level level, SubLevelAccess ship, Vec3 at) {
        return of(level).perTick(ship, level.getGameTime(), ship.logicalPose().transformPositionInverse(at), LONG_TICKS);
    }

    /**
     * How far the part of {@code ship} at {@code at}, a place in the world, goes in a tick, as of now: {@link #steadyPerTick}, which a
     * ship speeding up does not leave behind.
     */
    public static Vec3 speedAt(Level level, SubLevelAccess ship, Vec3 at) {
        return of(level).steadyPerTick(ship, level.getGameTime(), ship.logicalPose().transformPositionInverse(at));
    }

    /**
     * The furthest the part of {@code ship} at {@code at} went along {@code way} in one of the last {@code ticks} ticks, but for the very furthest,
     * which may be a jump. A client's copy of a ship misses a tick now and then and may catch it up in one; this looks past both. A ship that has
     * really stopped reads nothing that many ticks on, where {@link #speedAt} takes about seven to come down.
     */
    public static double fastestLately(Level level, SubLevelAccess ship, Vec3 at, Vec3 way, int ticks) {
        long tick = level.getGameTime();
        return secondFastest(of(level).see(ship, tick), ship.logicalPose().transformPositionInverse(at), way, tick, ticks);
    }

    /** {@link #fastestLately} over the poses {@code all}, as of game tick {@code tick}. Pure. */
    static double secondFastest(Iterable<Seen> all, Vec3 point, Vec3 way, long tick, int ticks) {
        Vec3 before = null;
        long when = 0;
        double fastest = 0.0;
        double second = 0.0;
        for (Seen seen : all) {
            if (seen.tick() < tick - ticks) {
                continue;
            }
            Vec3 now = seen.pose().transformPosition(point);
            if (before != null) {
                double went = now.subtract(before).dot(way) / (seen.tick() - when);
                second = Math.max(second, Math.min(went, fastest));
                fastest = Math.max(fastest, went);
            }
            before = now;
            when = seen.tick();
        }
        return second;
    }

    /**
     * How far {@code point}, in the ship's own coordinates, goes in a tick as of game tick {@code tick}, read over the last
     * {@link #LONG_TICKS} ticks, one axis at a time ({@link #steadyAxis}). The plain average over the window is the speed half a window
     * ago, so a ship that speeds up all the time, as one a black hole pulls or one in orbit does, read 10 ticks of its speeding up
     * behind: a body floating inside with the dampener on drifted toward a wall at about 5 blocks a second (known issue L154). Where the
     * poses show steady speeding up clearly, the reading is the speed now of the curve that fits them best; otherwise, and with fewer than
     * {@link #FIT_POSES} poses, the plain average.
     */
    Vec3 steadyPerTick(SubLevelAccess ship, long tick, Vec3 point) {
        List<Seen> window = see(ship, tick).stream().filter(seen -> seen.tick() >= tick - LONG_TICKS).toList();
        double[] times = new double[window.size()];
        for (int i = 0; i < times.length; i++) {
            times[i] = window.get(i).tick() - tick;
        }
        Fit fit = window.size() < FIT_POSES ? null : fit(times);
        if (fit == null) {
            return perTick(ship, tick, point, LONG_TICKS);
        }
        // Places are taken from where the point is now, so the sums stay small; every reading below is the same for places all shifted alike.
        Vec3 now = ship.logicalPose().transformPosition(point);
        double[] x = new double[times.length];
        double[] y = new double[times.length];
        double[] z = new double[times.length];
        for (int i = 0; i < times.length; i++) {
            Seen seen = window.get(i);
            Vec3 from = (seen.tick() == tick ? now : seen.pose().transformPosition(point)).subtract(now);
            x[i] = from.x;
            y[i] = from.y;
            z[i] = from.z;
        }
        return new Vec3(steadyAxis(fit, times, x), steadyAxis(fit, times, y), steadyAxis(fit, times, z));
    }

    /**
     * How far one axis of a point goes in a tick, as of time 0, from its {@code places} at {@code times} (in ticks, oldest first, the newest
     * at 0; at least {@link #FIT_POSES} of them, as {@code fit} was made for). It starts from the plain average, (newest place - oldest) /
     * the ticks between, and moves toward the fit's speed now by the fit's share:
     * <ul>
     * <li>The fit's speed is held within the slowest and fastest of the window's own steps, each pose's place less the one before over
     * the ticks between. A fit of a smooth curve overshoots a sudden change: after a dead stop from v it read about -0.48 v some 8 to 19
     * ticks later, so a crew member taking off 12 ticks after a ship rammed rock at 40 blocks a second flew off backwards at about 19
     * while the hull stood still; after a sudden start, up to 1.48 v. Held, a stop reads nothing at worst and a start v. Steady speeding
     * up reads its last step, which on a ship Sable moves (speed first, then place) is its speed now: the fit alone read half a tick's
     * speeding up over it.</li>
     * <li>Its share is nothing until the fit's speeding up stands {@link #FIT_FROM} standard errors clear of the places' scatter round the
     * curve, and whole from {@link #FIT_WHOLE}, so a client's slips and stalls read as the plain average. That share is then taken a quarter
     * for each tick the poses span over {@code FIT_POSES - 2}: a quarter at 15, whole from {@link #FIT_SPAN}.</li>
     * </ul>
     * Every reading lies within the window's slowest and fastest steps. Pure, for unit tests.
     */
    static double steadyAxis(Fit fit, double[] times, double[] places) {
        return steadyAxis(fit, times, places, null);
    }

    /** {@link #steadyAxis}, also putting the fit's held speed in {@code parts[0]} and its share in {@code parts[1]} when given. */
    private static double steadyAxis(Fit fit, double[] times, double[] places, @Nullable double[] parts) {
        int last = times.length - 1;
        double span = times[last] - times[0];
        double average = (places[last] - places[0]) / span;
        double slowest = Double.POSITIVE_INFINITY;
        double fastest = Double.NEGATIVE_INFINITY;
        for (int i = 1; i <= last; i++) {
            double step = (places[i] - places[i - 1]) / (times[i] - times[i - 1]);
            slowest = Math.min(slowest, step);
            fastest = Math.max(fastest, step);
        }
        double start = 0.0;
        double speed = 0.0;
        double curve = 0.0;
        for (int i = 0; i <= last; i++) {
            start += fit.start()[i] * places[i];
            speed += fit.speed()[i] * places[i];
            curve += fit.curve()[i] * places[i];
        }
        double scatter = 0.0;
        for (int i = 0; i <= last; i++) {
            double off = places[i] - (start + speed * times[i] + curve * times[i] * times[i]);
            scatter += off * off;
        }
        // The standard error of the curve's number: the places' scatter round the curve, as the fit's three numbers leave it free.
        double error = Math.sqrt(scatter / (times.length - 3) * fit.curveSpread());
        double clear = Math.abs(curve);
        double share = clear >= FIT_WHOLE * error ? 1.0 : clear <= FIT_FROM * error ? 0.0 : (clear - FIT_FROM * error) / ((FIT_WHOLE - FIT_FROM) * error);
        share *= Math.min(1.0, (span - (FIT_POSES - 2)) / (FIT_SPAN - (FIT_POSES - 2)));
        // Not Math.clamp, which throws on a bound that is not a number: a pose that is not a number reads as one here, as it always did.
        double held = Math.max(slowest, Math.min(fastest, speed));
        if (parts != null) {
            parts[0] = held;
            parts[1] = share;
        }
        return average + share * (held - average);
    }

    /**
     * What {@link #speedAt} read for a place on a ship, taken apart, for {@code debug frame}, {@code debug flight} and the photo facts
     * (n1130y-debug-frame, n1201d-debug-frame-speeds): speeds in blocks a tick.
     *
     * @param poses   how many poses the window holds
     * @param span    the ticks from its oldest pose to its newest
     * @param newest  the game tick of the newest pose, which the reading is as of
     * @param average the plain average over the window, (newest place - oldest) / span
     * @param fit     the fit's speed now, held within the window's steps, or null with fewer than {@link #FIT_POSES} poses
     * @param share   the fit's share of the reading on each axis, 0 without a fit
     * @param read    what {@link #speedAt} gave: the average moved toward the fit by its share
     * @param fastest the longest single step between poses in the window, blocks a tick
     */
    public record Reading(int poses, long span, long newest, Vec3 average, @Nullable Vec3 fit, Vec3 share, Vec3 read, double fastest) {}

    /** The window {@link #speedAt} reads over and the poses {@link #FIT_POSES} a fit needs: for the readouts' wording. */
    public static final int WINDOW = LONG_TICKS;
    public static final int FIT_FROM_POSES = FIT_POSES;

    /**
     * {@link #speedAt} for {@code at}, a place in the world on {@code ship}, taken apart and read from the poses this side already holds,
     * as of the newest: null for a ship with no history here. Read only: it adds no pose, so a debug readout never changes what flight reads.
     */
    @Nullable
    public static Reading reading(Level level, SubLevelAccess ship, Vec3 at) {
        ArrayDeque<Seen> seen = of(level).ships.get(ship.getUniqueId());
        if (seen == null || seen.isEmpty()) {
            return null;
        }
        List<Seen> kept = List.copyOf(seen);
        Seen newest = kept.get(kept.size() - 1);
        return read(kept, newest.tick(), newest.pose().transformPositionInverse(at));
    }

    /** {@link #reading} from poses {@code kept} (oldest first), as of game tick {@code tick}, for {@code point} in the ship's own coordinates. Pure. */
    static Reading read(List<Seen> kept, long tick, Vec3 point) {
        List<Seen> window = kept.stream().filter(seen -> seen.tick() >= tick - LONG_TICKS && seen.tick() <= tick).toList();
        if (window.size() < 2) {
            return new Reading(window.size(), 0L, tick, Vec3.ZERO, null, Vec3.ZERO, Vec3.ZERO, 0.0);
        }
        int last = window.size() - 1;
        double[] times = new double[window.size()];
        double[] x = new double[times.length];
        double[] y = new double[times.length];
        double[] z = new double[times.length];
        Vec3 now = window.get(last).pose().transformPosition(point);
        double fastest = 0.0;
        Vec3 before = null;
        for (int i = 0; i < times.length; i++) {
            times[i] = window.get(i).tick() - tick;
            Vec3 place = window.get(i).pose().transformPosition(point);
            if (before != null) {
                fastest = Math.max(fastest, place.subtract(before).length() / Math.max(1.0, times[i] - times[i - 1]));
            }
            before = place;
            Vec3 from = place.subtract(now);
            x[i] = from.x;
            y[i] = from.y;
            z[i] = from.z;
        }
        long span = (long) (times[last] - times[0]);
        Vec3 average = new Vec3(x[last] - x[0], y[last] - y[0], z[last] - z[0]).scale(1.0 / Math.max(1L, span));
        Fit fit = window.size() < FIT_POSES ? null : fit(times);
        if (fit == null) {
            return new Reading(window.size(), span, tick, average, null, Vec3.ZERO, average, fastest);
        }
        double[] px = new double[2];
        double[] py = new double[2];
        double[] pz = new double[2];
        Vec3 read = new Vec3(steadyAxis(fit, times, x, px), steadyAxis(fit, times, y, py), steadyAxis(fit, times, z, pz));
        return new Reading(window.size(), span, tick, average, new Vec3(px[0], py[0], pz[0]), new Vec3(px[1], py[1], pz[1]), read, fastest);
    }

    /**
     * The least-squares fit of p = p0 + v t + c t² to places seen at given times: the weights of each of its three numbers (the number
     * is the sum of each weight times its place, one axis at a time), and {@code curveSpread}, which times the places' scatter round the
     * curve is the square of c's standard error.
     */
    record Fit(double[] start, double[] speed, double[] curve, double curveSpread) {}

    /**
     * The fit of a curve of steady speeding up, p = p0 + v t + c t² (c is half the speeding up), to places seen at {@code times} (in
     * ticks, the newest at 0 and the rest before it): v is the speed at time 0. The three numbers solve the 3 x 3 normal equations, whose
     * matrix M holds the sums of 1, t, t², t³ and t⁴ over the times; M's inverse is its cofactors over its determinant (M is symmetric,
     * so they are too), so each number's weight i is a row of cofactors dotted with (1, t, t²), over det. Whatever the times, the speed's
     * weights add to 0 (a shift of every place reads as nothing), its weights times t to 1 (a steady speed reads as itself) and its
     * weights times t² to 0 (steady speeding up leaves nothing behind); the curve's weights times t² add to 1. With 21 times a tick apart
     * no speed weight is over 0.07, the newest's; the plain average puts 0.05 on each end and nothing between. Null for fewer than three
     * different times, which fix no curve. Pure, for unit tests.
     */
    static Fit fit(double[] times) {
        double s0 = 0.0;
        double s1 = 0.0;
        double s2 = 0.0;
        double s3 = 0.0;
        double s4 = 0.0;
        for (double t : times) {
            s0 += 1.0;
            s1 += t;
            s2 += t * t;
            s3 += t * t * t;
            s4 += t * t * t * t;
        }
        double det = s0 * (s2 * s4 - s3 * s3) - s1 * (s1 * s4 - s2 * s3) + s2 * (s1 * s3 - s2 * s2);
        // Three different times make the matrix positive definite, so det > 0; fewer make it 0 (or rounding's dust of it).
        if (!(det > 1.0e-9 * Math.max(1.0, s0 * s2 * s4))) {
            return null;
        }
        double c00 = s2 * s4 - s3 * s3;
        double c01 = s2 * s3 - s1 * s4;
        double c02 = s1 * s3 - s2 * s2;
        double c11 = s0 * s4 - s2 * s2;
        double c12 = s1 * s2 - s0 * s3;
        double c22 = s0 * s2 - s1 * s1;
        double[] start = new double[times.length];
        double[] speed = new double[times.length];
        double[] curve = new double[times.length];
        for (int i = 0; i < times.length; i++) {
            double t = times[i];
            start[i] = (c00 + c01 * t + c02 * t * t) / det;
            speed[i] = (c01 + c11 * t + c12 * t * t) / det;
            curve[i] = (c02 + c12 * t + c22 * t * t) / det;
        }
        return new Fit(start, speed, curve, c22 / det);
    }

    /**
     * How {@code ship} is turning in the world, in radians a second, read from the poses this side has seen of it over the last
     * {@link #LONG_TICKS} ticks: zero for a ship with no history here (none of this side's bodies is near it). A client's only word of a
     * ship's spin; the server has Sable's own.
     */
    public static Vec3 spin(Level level, SubLevelAccess ship) {
        ArrayDeque<Seen> seen = of(level).ships.get(ship.getUniqueId());
        if (seen == null || seen.isEmpty()) {
            return Vec3.ZERO;
        }
        long tick = level.getGameTime();
        Seen oldest = seen.stream().filter(one -> one.tick() >= tick - LONG_TICKS).findFirst().orElse(null);
        return oldest == null ? Vec3.ZERO : com.voidreclaimer.space.SpinGravity.spin(oldest.pose().orientation(), ship.logicalPose().orientation(), tick - oldest.tick());
    }

    /**
     * Adds {@code ship} as it is at game tick {@code tick}, and drops what has gone out of the window. A ship moved in one step (a jump,
     * an orbit catch-up, {@code debug shipjump}) has its history moved with it ({@link #movedBy}), so its speed reads as before the move
     * and not the move spread over the window (known issue ship-move-frame-spike; the owner's "Build it" on
     * n1130w-forget-moved-ship-motion). Each side sees the move in the poses it gets, so no word of it crosses the network.
     */
    ArrayDeque<Seen> see(SubLevelAccess ship, long tick) {
        ArrayDeque<Seen> seen = ships.computeIfAbsent(ship.getUniqueId(), id -> new ArrayDeque<>());
        if (seen.isEmpty() || seen.peekLast().tick() != tick) {
            Pose3d now = new Pose3d(ship.logicalPose());
            Vec3 move = seen.isEmpty() ? null : movedBy(List.copyOf(seen), tick, now);
            if (move != null) {
                ArrayDeque<Seen> shifted = new ArrayDeque<>();
                for (Seen one : seen) {
                    Pose3d pose = new Pose3d(one.pose());
                    pose.position().add(move.x, move.y, move.z);
                    shifted.addLast(new Seen(one.tick(), pose));
                }
                seen.clear();
                seen.addAll(shifted);
            }
            seen.addLast(new Seen(tick, now));
        }
        while (seen.peekFirst().tick() < tick - LONG_TICKS) {
            seen.removeFirst();
        }
        return seen;
    }

    /**
     * Drops every ship not seen within the window as of game tick {@code tick}: one that has gone, or is far from every body. Nothing
     * reads poses that old, so only the map shrinks. One seen "after" {@code tick} goes too: it is another world's, left in this
     * session, and its ticks mean nothing here.
     */
    void forget(long tick) {
        ships.values().removeIf(seen -> seen.isEmpty() || seen.peekLast().tick() < tick - LONG_TICKS || seen.peekLast().tick() > tick);
    }

    /**
     * The one-step move in {@code now}, the pose at game tick {@code tick}, after the poses {@code seen} (oldest first, all before
     * {@code tick}), or null for none: a step from the last seen pose of more than {@link com.voidreclaimer.flight.GForceTrack#JUMP} blocks
     * a tick, beyond any ship's flight and a client's catching up, less what the history's own speed would have carried it over the gap.
     */
    static Vec3 movedBy(List<Seen> seen, long tick, Pose3d now) {
        Seen last = seen.get(seen.size() - 1);
        long gap = Math.max(1L, tick - last.tick());
        Vec3 step = position(now).subtract(position(last.pose()));
        if (step.length() <= com.voidreclaimer.flight.GForceTrack.JUMP * gap) {
            return null;
        }
        Seen first = seen.get(0);
        long over = last.tick() - first.tick();
        Vec3 speed = over > 0 ? position(last.pose()).subtract(position(first.pose())).scale(1.0 / over) : Vec3.ZERO;
        return step.subtract(speed.scale(gap));
    }

    private static Vec3 position(Pose3d pose) {
        return new Vec3(pose.position().x(), pose.position().y(), pose.position().z());
    }

    /** How many ships this side keeps poses of. */
    int kept() {
        return ships.size();
    }

    /** How far {@code point}, in the ship's own coordinates, goes in a tick, as of game tick {@code tick}. */
    Vec3 perTick(SubLevelAccess ship, long tick, Vec3 point) {
        return perTick(ship, tick, point, TICKS);
    }

    private Vec3 perTick(SubLevelAccess ship, long tick, Vec3 point, int over) {
        Seen oldest = see(ship, tick).stream().filter(seen -> seen.tick() >= tick - over).findFirst().orElseThrow();
        long ticks = tick - oldest.tick();
        if (ticks <= 0 && fresh(ship, tick)) {
            return Vec3.ZERO;
        }
        Vec3 now = ship.logicalPose().transformPosition(point);
        // Nothing to go on yet: this ship has only just come near a body.
        Vec3 then = ticks > 0 ? oldest.pose().transformPosition(point) : ship.lastPose().transformPosition(point);
        return now.subtract(then).scale(1.0 / Math.max(1L, ticks));
    }
}
