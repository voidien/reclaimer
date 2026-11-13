package com.voidreclaimer.space.hold;

import com.voidreclaimer.network.HeldStatePayload;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * The server's word that the local player is held, heard before the vessel it is held on has reached this client (a login, a dimension
 * change). The client can't place the body without the ship's pose, so it lets go at once; the server still holds it, and tells its own
 * player nothing between a hold's changes. This keeps the word and hands it back once the ship is here, so the client takes the hold up
 * again instead of staying free beside a body the server holds ({@code Holds.applySync}). Client thread only.
 */
final class PendingHold {
    /** Ticks the word is kept: past this the vessel isn't coming, and the server's next change of hold says all. */
    static final int MOST_WAIT = 600;

    @Nullable
    private HeldStatePayload word;
    private int waited;

    /** Keeps {@code payload}, the server's word on a hold whose ship isn't here, in place of any older. */
    void offer(HeldStatePayload payload) {
        word = payload;
        waited = 0;
    }

    /** Forgets the word: the server let go, or the hold is placed. */
    void clear() {
        word = null;
        waited = 0;
    }

    /** The ship the kept word is for, or null. */
    @Nullable
    UUID ship() {
        return word == null ? null : word.ship();
    }

    /** One client tick: the kept word once its ship is here (and forgotten), null while it waits, or after {@link #MOST_WAIT} ticks of waiting. */
    @Nullable
    HeldStatePayload tick(Predicate<UUID> shipHere) {
        if (word == null) {
            return null;
        }
        if (shipHere.test(word.ship())) {
            HeldStatePayload ready = word;
            clear();
            return ready;
        }
        if (++waited > MOST_WAIT) {
            clear();
        }
        return null;
    }
}
