package com.voidreclaimer.link;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Which lost shell each player has already had a warning logged for. A shell that dies and cannot wake its player (a home body that
 * cannot be read, on a broken save) stays where it died, and inside a black hole's edge it dies again every tick: the warning is
 * logged once for each shell, not twenty times a second (the owner's answer of 2026-11-27, row n1127d-hole-edge-log-once). Not
 * saved: after a restart the line is logged once more, which is wanted. Lives on the server thread.
 */
final class LostShellLog {
    private final Map<UUID, UUID> said = new HashMap<>();

    /** Whether this is the first failed wake of {@code player} out of {@code shell}; it is remembered either way. */
    boolean first(UUID player, UUID shell) {
        return !shell.equals(said.put(player, shell));
    }

    /** {@code player} woke, or left: the next shell lost, even the same one again, is news. */
    void forget(UUID player) {
        said.remove(player);
    }

    void clear() {
        said.clear();
    }
}
