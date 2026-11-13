package com.voidreclaimer.flight;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;

/**
 * What the server's speed check has made of one player since the player's tracker began (login or respawn), for {@code /void_reclaimer debug speedcheck}
 * (idea i111): how many checks ran, how many ended in a pull back, how near the limit a passing check came, and the last pull back. A body pulled back in
 * legal flight shows as a pull back that went only a little over; a limit set too tight shows as a closest pass near 100% with no pull back at all. Not saved.
 */
public final class SpeedCheckStats {
    /** One check: how far the body moved over the window, how far it was allowed to, the window's length in ticks, and the game time. */
    public record Check(double moved, double allowed, int ticks, long at) {
        /** The share of the allowed distance the body used. */
        public double share() {
            return allowed > 0.0 ? moved / allowed : 0.0;
        }
    }

    private long checks;
    private long pullBacks;
    @Nullable
    private Check closest;
    @Nullable
    private Check lastPullBack;

    /** One check over a full window; {@code pulledBack} when it broke the limit. */
    public void record(double moved, double allowed, int ticks, long at, boolean pulledBack) {
        checks++;
        Check check = new Check(moved, allowed, ticks, at);
        if (pulledBack) {
            pullBacks++;
            lastPullBack = check;
        } else if (closest == null || check.share() > closest.share()) {
            closest = check;
        }
    }

    public long checks() {
        return checks;
    }

    public long pullBacks() {
        return pullBacks;
    }

    /** The passing check that came nearest the limit, or null before one. */
    @Nullable
    public Check closest() {
        return closest;
    }

    @Nullable
    public Check lastPullBack() {
        return lastPullBack;
    }

    /** The lines of {@code debug speedcheck} for {@code player}, at game time {@code now}. */
    public List<String> lines(String player, long now) {
        List<String> lines = new ArrayList<>();
        lines.add("Speed check for " + player + " (since login or respawn): " + checks + (checks == 1 ? " check, " : " checks, ") + pullBacks + " pulled back");
        lines.add(closest == null ? "  closest pass: none yet (a check needs a second of thruster flight)"
                : "  closest pass: " + percent(closest) + " of the distance allowed (moved " + number(closest.moved()) + " of " + number(closest.allowed())
                        + " blocks in " + closest.ticks() + " ticks), " + ago(now, closest.at()));
        lines.add(lastPullBack == null ? "  last pull back: none"
                : "  last pull back: moved " + number(lastPullBack.moved()) + " of " + number(lastPullBack.allowed()) + " blocks allowed in "
                        + lastPullBack.ticks() + " ticks (" + percent(lastPullBack) + "), " + ago(now, lastPullBack.at()));
        return lines;
    }

    private static String percent(Check check) {
        return Math.round(check.share() * 100.0) + "%";
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String ago(long now, long at) {
        long seconds = Math.max(0L, now - at) / 20L;
        return seconds < 120L ? seconds + " s ago" : seconds / 60L + " min ago";
    }
}
