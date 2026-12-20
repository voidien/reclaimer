package com.voidreclaimer.discovery;

/** When a discovery comes next. Pure, so it can be unit tested. */
public final class DiscoverySchedule {
    /** Ticks in a second of game time. */
    public static final int TICKS_A_SECOND = 20;
    /** What {@link #gapTicks} gives for an entry that never comes by itself. */
    public static final long NEVER = -1L;

    private DiscoverySchedule() {}

    /**
     * The gap before an entry's next run, in ticks: its mean {@code everySeconds}, strayed by up to {@code jitter} of it either way as
     * {@code roll} (0 up to 1) says, times {@code rateScale}. At least a second; {@link #NEVER} for an entry of 0 seconds or a scale of 0.
     */
    public static long gapTicks(int everySeconds, double jitter, double rateScale, double roll) {
        if (everySeconds <= 0 || rateScale <= 0.0) {
            return NEVER;
        }
        double stray = Math.clamp(jitter, 0.0, 1.0) * (2.0 * Math.clamp(roll, 0.0, 1.0) - 1.0);
        long ticks = Math.round(everySeconds * (1.0 + stray) * rateScale * TICKS_A_SECOND);
        return Math.max(ticks, TICKS_A_SECOND);
    }

    /** Whether an entry planned for {@code next} is due at {@code now}. */
    public static boolean due(long next, long now) {
        return next != NEVER && now >= next;
    }

    /** The game time a run started at {@code start} ends at, lasting {@code durationSeconds}. */
    public static long endTick(long start, int durationSeconds) {
        return start + (long) Math.max(durationSeconds, 1) * TICKS_A_SECOND;
    }
}
