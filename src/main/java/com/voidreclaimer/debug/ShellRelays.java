package com.voidreclaimer.debug;

import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.RangeModule;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * {@code link shells}' line under each shell (n1116z-range-mark-shells): whether the shell passes the signal on as a node of the network
 * ({@link RangeModule#relaysNow}) and its reach, or why not. Read-only.
 */
public final class ShellRelays {
    private ShellRelays() {}

    /** The line for {@code known}, with {@code worn} the shell the player is in, if any. */
    public static String line(LinkState.KnownShell known, Optional<UUID> worn) {
        return line(known.relays(), worn.equals(Optional.of(known.shell())), known.gone(), known.wrecked(), known.missing(), RangeModule.range());
    }

    /**
     * The line from what it reads: whether the shell was left wearing a Range Module with the power for it ({@code leftRelaying}), is the
     * one the player is in, is gone, wrecked or missing, and a Range Module's reach in blocks. Pure, for unit tests.
     */
    static String line(boolean leftRelaying, boolean inUse, boolean gone, boolean wrecked, boolean missing, double reach) {
        if (!leftRelaying) {
            return "relays: no (left without a Range Module, or without the power for one)";
        }
        String why = gone ? "gone" : wrecked ? "wrecked" : missing ? "missing: a link looked for it and did not find it" : inUse ? "in use: the body relays, if it can" : null;
        return why == null ? String.format(Locale.ROOT, "relays: yes, reach %.0f blocks", reach) : "relays: no (left wearing a Range Module, but " + why + ")";
    }
}
