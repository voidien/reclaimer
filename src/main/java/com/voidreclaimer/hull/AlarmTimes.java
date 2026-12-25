package com.voidreclaimer.hull;

import javax.annotation.Nullable;

/**
 * One vessel's alarm, by game time: it sounds for a while after each hit, and for as long as a panel keeps calling it. A hand that silences it ends
 * both; the next hit sounds it again. Pure, so it can be unit tested; {@link ShipAlarms} keeps one for each vessel that has needed it.
 */
public final class AlarmTimes {
    /** How long one call of a panel lasts, in ticks. A panel calls again well within it. */
    public static final int CALL = 30;

    private long hitUntil = Long.MIN_VALUE;
    private long callUntil = Long.MIN_VALUE;
    private long silencedAt = Long.MIN_VALUE;

    /** The vessel took damage: it sounds for {@code ticks} from {@code now}. */
    public void hit(long now, int ticks) {
        hitUntil = Math.max(hitUntil, now + ticks);
    }

    /** A hand set it off just now, whatever silenced it before. */
    public void start(long now) {
        silencedAt = Long.MIN_VALUE;
        call(now);
    }

    /** A panel set off earlier still calls. */
    public void call(long now) {
        callUntil = now + CALL;
    }

    public void silence(long now) {
        hitUntil = Long.MIN_VALUE;
        callUntil = Long.MIN_VALUE;
        silencedAt = now;
    }

    /** Whether it was silenced since a panel was set off at {@code then}: that panel calls no more. */
    public boolean silencedSince(long then) {
        return silencedAt >= then;
    }

    public boolean sounds(long now) {
        return reason(now) != null;
    }

    /** Why it sounds: {@code "called"} by a panel, which comes first, or {@code "damage"}; null while it is quiet. */
    @Nullable
    public String reason(long now) {
        return now < callUntil ? "called" : now < hitUntil ? "damage" : null;
    }
}
