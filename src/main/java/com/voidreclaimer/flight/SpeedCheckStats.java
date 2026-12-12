package com.voidreclaimer.flight;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;

/**
 * What the server's speed check has made of one player since the player's tracker began (login or respawn), for {@code /void_reclaimer debug speedcheck}
 * (idea i111): how many checks ran, how many ended in a pull back, how near the limit a passing check came, and the last pull back. A body pulled back in
 * legal flight shows as a pull back that went only a little over; a limit set too tight shows as a closest pass near 100% with no pull back at all. Not saved.
 * It also counts vanilla's own pull backs of a moving player, "moved too quickly" and "moved wrongly" ({@code mixin/VanillaPullBackCountMixin}), with the
 * gap and whether the player was held or just let go, so a multiplayer check reads a number, not the server log (speedcheck-pullbacks, 2026-12-11).
 */
public final class SpeedCheckStats {
    /** One check: how far the body moved over the window, how far it was allowed to, the window's length in ticks, and the game time. */
    public record Check(double moved, double allowed, int ticks, long at) {
        /** The share of the allowed distance the body used. */
        public double share() {
            return allowed > 0.0 ? moved / allowed : 0.0;
        }
    }

    /** How many server ticks after a let-go a vanilla pull back counts as near it: two seconds, four times {@code ReleaseGrace.TICKS}. */
    public static final long NEAR_LET_GO_TICKS = 40L;

    /**
     * One of vanilla's own pull backs: "moved too quickly" ({@code tooQuick}) or "moved wrongly", how far off the packet was ({@code gap}, in blocks), whether
     * the player was held, the server ticks since the server last let it go (-1 for never), and the game time.
     */
    public record VanillaPullBack(boolean tooQuick, double gap, boolean held, long sinceLetGo, long at) {
        /** Whether it came a few ticks after a let-go, the player no longer held. */
        public boolean nearLetGo() {
            return !held && sinceLetGo >= 0L && sinceLetGo <= NEAR_LET_GO_TICKS;
        }
    }

    private long checks;
    private long pullBacks;
    @Nullable
    private Check closest;
    @Nullable
    private Check lastPullBack;
    private long tooQuick;
    private long wrongly;
    private long vanillaHeld;
    private long vanillaNearLetGo;
    @Nullable
    private VanillaPullBack lastVanilla;
    /** Windows over the limit let go because the body had slowed off a kept drift ({@code FlightTracker.leftDrift}), and the last's tick. */
    private long excused;
    private long lastExcused;

    /** A window over the limit let go at {@code at}: the body slowed off the drift kept from a lost frame, so its window restarts in the world. */
    public void recordExcused(long at) {
        excused++;
        lastExcused = at;
    }

    public long excused() {
        return excused;
    }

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

    /** One of vanilla's own pull backs (see {@link VanillaPullBack}). */
    public void recordVanilla(boolean tooQuick, double gap, boolean held, long sinceLetGo, long at) {
        VanillaPullBack pullBack = new VanillaPullBack(tooQuick, gap, held, sinceLetGo, at);
        if (tooQuick) {
            this.tooQuick++;
        } else {
            wrongly++;
        }
        if (held) {
            vanillaHeld++;
        } else if (pullBack.nearLetGo()) {
            vanillaNearLetGo++;
        }
        lastVanilla = pullBack;
    }

    /** Vanilla's "moved too quickly" pull backs. */
    public long tooQuick() {
        return tooQuick;
    }

    /** Vanilla's "moved wrongly" pull backs. */
    public long wrongly() {
        return wrongly;
    }

    /** Vanilla's pull backs of the player while held. */
    public long vanillaHeld() {
        return vanillaHeld;
    }

    /** Vanilla's pull backs of the player within {@link #NEAR_LET_GO_TICKS} of a let-go. */
    public long vanillaNearLetGo() {
        return vanillaNearLetGo;
    }

    @Nullable
    public VanillaPullBack lastVanilla() {
        return lastVanilla;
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
        if (excused > 0L) {
            lines.add("  let go off a drift: " + excused + (excused == 1 ? " window" : " windows") + " over the limit as the body slowed off a lost frame's"
                    + " speed (the window restarted in the world), the last " + ago(now, lastExcused));
        }
        long vanilla = tooQuick + wrongly;
        if (vanilla == 0L) {
            lines.add("  vanilla pull backs: none");
        } else {
            lines.add("  vanilla pull backs: " + vanilla + " (" + tooQuick + " moved too quickly, " + wrongly + " moved wrongly; " + vanillaHeld + " held, "
                    + vanillaNearLetGo + " within " + NEAR_LET_GO_TICKS + " ticks of a let-go)");
            lines.add("  last vanilla pull back: " + (lastVanilla.tooQuick() ? "moved too quickly" : "moved wrongly") + ", " + number(lastVanilla.gap())
                    + " blocks off, " + (lastVanilla.held() ? "held" : lastVanilla.sinceLetGo() < 0L ? "never let go" : lastVanilla.sinceLetGo() + " ticks after a let-go")
                    + ", " + ago(now, lastVanilla.at()));
        }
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
