package com.voidreclaimer.debug;

import com.voidreclaimer.network.PlayerCache;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * {@code debug playercaches}: every {@code network/PlayerCache} (what a sender last told each player), with how many players each holds
 * something for, and any held for a player who is not online (the owner's idea t1121a-playercache-readout, the reviewer's of
 * n1119i-near-sender). A cache forgets a player at logout, so a name here for someone who has left means a sender is keeping what it should
 * have let go.
 */
public final class PlayerCachesReadout {
    private PlayerCachesReadout() {}

    /** The readout for the caches made so far, with {@code online} the players who are on the server now. */
    public static List<String> lines(Set<UUID> online) {
        return lines(PlayerCache.rows(), online);
    }

    /** The readout for {@code rows} as {@link PlayerCache#rows} gives them, with {@code online} the players who are on the server now. */
    public static List<String> lines(List<PlayerCache.Row> rows, Set<UUID> online) {
        List<String> lines = new ArrayList<>();
        if (rows.isEmpty()) {
            lines.add("No sender has made a player cache yet.");
            return lines;
        }
        int stale = 0;
        for (PlayerCache.Row row : rows) {
            stale += notOnline(row, online);
        }
        lines.add(count(rows.size(), "player cache") + ", " + online.size() + " online" + (stale == 0 ? "; none holds a player who has left."
                : "; " + stale + (stale == 1 ? " entry" : " entries") + " for a player who has left (a cache should forget a player at logout)."));
        for (PlayerCache.Row row : rows) {
            int gone = notOnline(row, online);
            lines.add("  " + row.name() + ": " + count(row.players().size(), "player")
                    + (gone == 0 ? "" : ", " + gone + " not online"));
        }
        return lines;
    }

    /** How many of the players {@code row} holds something for are not in {@code online}. */
    static int notOnline(PlayerCache.Row row, Set<UUID> online) {
        int gone = 0;
        for (UUID player : row.players()) {
            if (!online.contains(player)) {
                gone++;
            }
        }
        return gone;
    }

    private static String count(int n, String what) {
        return n + " " + what + (n == 1 ? "" : "s");
    }
}
