package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The speed a flying body gained between two of its own flight steps (the owner's "Build it" of 2026-11-27, row n1127a-debug-outside-push,
 * from replay finding 69: another mod's storm pushed a Mech every tick and for days nothing of ours could say so). {@link ThrusterFlight#travel}
 * leaves the body with a speed; whatever the body carries into its next step beyond that came from outside the step: another mod, a
 * mixin, a packet, a knock. {@code debug flight} and the photo facts print {@link #line}.
 *
 * <p>The measure is taken where the body flies, which in play is its client. It is kept by the player's id, so on the one machine of a
 * singleplayer game the server's {@code debug flight} reads what the client measured; a dedicated server has nothing and says so. Debug
 * only: nothing in the game reads it.
 */
public final class OutsidePush {
    private OutsidePush() {}

    /** A second of flight steps: the sum over these is the speed gained from outside in a second. */
    static final int SECOND = 20;
    /** The largest push is kept this many steps. */
    static final int KEPT = 200;
    /** Less than this in a step, in blocks a tick, is rounding. */
    static final double NOTHING = 1.0e-6;

    /** What is known of one flyer. Replaced whole each step, so a reader on another thread sees a finished one. */
    private record State(int tick, long nanos, Vec3 left, Vec3[] ring, int next, Vec3 last, Vec3 largest, int largestTick) {}

    /** A measure older than this is of a body that no longer flies (held, riding, logged out). */
    private static final long STALE_NANOS = 15_000_000_000L;

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    /** Called as a flight step begins, with the speed the body brings into it. */
    static void entering(Player player, Vec3 carried) {
        State state = STATES.get(player.getUUID());
        if (state == null || player.tickCount - state.tick() != 1) {
            // Not the step after the last one: what happened in between was not flight, so there is nothing to compare.
            STATES.remove(player.getUUID());
            return;
        }
        Vec3 push = carried.subtract(state.left());
        if (push.lengthSqr() < NOTHING * NOTHING) {
            push = Vec3.ZERO;
        }
        Vec3[] ring = state.ring().clone();
        ring[state.next()] = push;
        boolean larger = push.lengthSqr() > state.largest().lengthSqr() || player.tickCount - state.largestTick() > KEPT;
        STATES.put(player.getUUID(), new State(state.tick(), state.nanos(), state.left(), ring, (state.next() + 1) % SECOND, push, larger ? push : state.largest(),
                larger ? player.tickCount : state.largestTick()));
    }

    /** Called as a flight step ends, with the speed it leaves the body. */
    static void leaving(Player player, Vec3 left) {
        State state = STATES.get(player.getUUID());
        if (state == null) {
            Vec3[] ring = new Vec3[SECOND];
            java.util.Arrays.fill(ring, Vec3.ZERO);
            state = new State(player.tickCount, System.nanoTime(), left, ring, 0, Vec3.ZERO, Vec3.ZERO, player.tickCount);
        }
        STATES.put(player.getUUID(), new State(player.tickCount, System.nanoTime(), left, state.ring(), state.next(), state.last(), state.largest(), state.largestTick()));
    }

    /** The line for {@code player}, or the one that says nothing was measured on this machine. */
    public static String line(Player player) {
        State state = STATES.get(player.getUUID());
        if (state == null || System.nanoTime() - state.nanos() > STALE_NANOS) {
            return line(null, null, null, 0);
        }
        Vec3 second = Vec3.ZERO;
        for (Vec3 push : state.ring()) {
            second = second.add(push);
        }
        return line(state.last(), second, state.largest(), Math.max(0, state.tick() - state.largestTick()));
    }

    /**
     * The words. Speeds come in blocks a tick: {@code last} is the last step's push, {@code second} the sum over the last second of
     * steps, {@code largest} the largest single push kept and {@code ago} how many steps back it was. All null when nothing was measured.
     */
    public static String line(@Nullable Vec3 last, @Nullable Vec3 second, @Nullable Vec3 largest, int ago) {
        if (last == null || second == null || largest == null) {
            return "Pushed from outside the flight step: not measured (no flight step of this body ran on this machine in the last 15 s; in play a body flies on its client: photo facts, `Client: pushed from outside`)";
        }
        double per = FlightStats.TICKS_PER_SECOND;
        if (second.lengthSqr() == 0.0 && largest.lengthSqr() == 0.0) {
            return "Pushed from outside the flight step: nothing in the last " + KEPT / SECOND + " s (no other mod, mixin or packet changed the body's speed between its steps)";
        }
        String way = second.lengthSqr() == 0.0 ? "" : " toward " + way(second);
        return String.format(Locale.ROOT, "Pushed from outside the flight step: %.2f b/s gained in the last step, %.2f b/s over the last second%s; the largest single push in the last %d s was %.2f b/s, %d steps ago"
                + " (speed the body did not have when its own step ended: another mod, a mixin, a packet or a knock)",
                last.length() * per, second.length() * per, way, KEPT / SECOND, largest.length() * per, ago);
    }

    private static String way(Vec3 push) {
        Vec3 unit = push.normalize();
        return String.format(Locale.ROOT, "%.2f %.2f %.2f", unit.x, unit.y, unit.z);
    }
}
