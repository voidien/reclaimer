package com.voidreclaimer.debug;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The per-second arithmetic of a play-test recording ({@link PlaytestRecorder}): when a sample is due (every {@link #INTERVAL} server ticks
 * from the start), the server's ticks a second and milliseconds a tick over the last second, and each player's speed as the server saw it
 * between two samples. Pure: times come in as arguments, so the unit tests drive it without a server.
 */
public final class PlaytestSampler {
    /** Server ticks between two samples: one second at full speed. */
    public static final int INTERVAL = 20;

    /** The server's last second: ticks a second (by the wall clock) and the mean milliseconds a tick took. */
    public record Second(double tps, double mspt) {}

    private record Last(String dim, double x, double y, double z, long tick) {}

    private final long startTick;
    private long windowStartNanos;
    private long tickStartNanos = -1L;
    private int ticks;
    private long tickNanos;
    private final Map<UUID, Last> last = new HashMap<>();

    /** A sampler whose first sample falls {@link #INTERVAL} ticks after {@code startTick}; {@code nowNanos} opens the first second. */
    public PlaytestSampler(long startTick, long nowNanos) {
        this.startTick = startTick;
        this.windowStartNanos = nowNanos;
    }

    /** A server tick begins. */
    public void tickStart(long nanos) {
        tickStartNanos = nanos;
    }

    /** The tick that began at the last {@link #tickStart} ends: it counts toward this second. A tick whose start was not seen is not timed. */
    public void tickEnd(long nanos) {
        if (tickStartNanos >= 0L) {
            ticks++;
            tickNanos += Math.max(0L, nanos - tickStartNanos);
            tickStartNanos = -1L;
        }
    }

    /** Whether server tick {@code tick} ends a sampled second. */
    public boolean due(long tick) {
        return tick > startTick && (tick - startTick) % INTERVAL == 0;
    }

    /** Closes the second at {@code nowNanos}: its ticks a second and mean tick time, both 0 for a second with no timed tick; opens the next. */
    public Second second(long nowNanos) {
        double seconds = (nowNanos - windowStartNanos) / 1.0e9;
        Second second = new Second(ticks == 0 || seconds <= 0.0 ? 0.0 : ticks / seconds, ticks == 0 ? 0.0 : tickNanos / 1.0e6 / ticks);
        windowStartNanos = nowNanos;
        ticks = 0;
        tickNanos = 0L;
        return second;
    }

    /**
     * Blocks a second {@code player} moved since its last sample, by the server's own record of where it was; NaN for its first sample, a
     * sample in another dimension than the last, or one in the same tick. Keeps this sample for the next.
     */
    public double speed(UUID player, String dim, double x, double y, double z, long tick) {
        Last before = last.put(player, new Last(dim, x, y, z, tick));
        if (before == null || !before.dim().equals(dim) || tick <= before.tick()) {
            return Double.NaN;
        }
        double dx = x - before.x();
        double dy = y - before.y();
        double dz = z - before.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz) * INTERVAL / (tick - before.tick());
    }

    /** Forgets {@code player}'s last sample (it left), so its next speed is not measured across the gap. */
    public void forget(UUID player) {
        last.remove(player);
    }
}
