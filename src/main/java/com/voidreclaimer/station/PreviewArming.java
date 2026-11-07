package com.voidreclaimer.station;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Which station heart each player has previewed and until when (UI 6.1): the first sneak-use on a heart previews, and a second on the same
 * heart before the preview runs out does the job, the one it previewed: if the heart was assembled or set down meanwhile (by CC, say),
 * the use previews again rather than doing the other job unseen. A failed preview arms nothing. Pure apart from the server's one copy ({@link #SERVER}),
 * which forgets a player who logs out and everything when the server stops.
 */
public final class PreviewArming {
    /** How long a preview stays armed, in ticks: 10 seconds. */
    public static final int TICKS = 200;

    /** The server's own. */
    public static final PreviewArming SERVER = new PreviewArming();

    private record Armed(UUID heart, boolean setDown, long until) {}

    private final Map<UUID, Armed> armed = new HashMap<>();

    /**
     * Arms {@code player}'s preview of {@code heart} from game time {@code now}, in place of any other.
     *
     * @param setDown whether the preview was of setting a station down, rather than of assembling one
     */
    public void arm(UUID player, UUID heart, boolean setDown, long now) {
        armed.put(player, new Armed(heart, setDown, now + TICKS));
    }

    /**
     * Whether {@code player} previewed {@code heart} doing the same job ({@code setDown}) and the preview has not run out at {@code now}.
     * Either way the preview is used up: a second sneak-use on another heart, or on one whose state changed, previews instead.
     */
    public boolean take(UUID player, UUID heart, boolean setDown, long now) {
        Armed was = armed.remove(player);
        return matches(was, heart, setDown, now);
    }

    /** Whether {@code player} has a live preview of {@code heart} doing that job at {@code now}, without using it up. */
    public boolean armed(UUID player, UUID heart, boolean setDown, long now) {
        return matches(armed.get(player), heart, setDown, now);
    }

    private static boolean matches(Armed was, UUID heart, boolean setDown, long now) {
        return was != null && was.heart().equals(heart) && was.setDown() == setDown && now <= was.until();
    }

    /** Forgets {@code player}'s preview. */
    public void forget(UUID player) {
        armed.remove(player);
    }

    /** Forgets every preview. */
    public void clear() {
        armed.clear();
    }
}
