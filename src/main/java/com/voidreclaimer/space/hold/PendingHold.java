package com.voidreclaimer.space.hold;

import com.voidreclaimer.network.HeldStatePayload;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import org.joml.Quaterniondc;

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

    /**
     * Puts {@code lookFrom} (the ship's orientation a crossing's exact turn starts from, {@code HeldStatePayload.lookFrom}) into the kept
     * word if it is for {@code ship}, so the hold takes it up with the word; true if it did. The wait goes on as it was.
     */
    boolean addLookFrom(UUID ship, Quaterniondc lookFrom) {
        if (word == null || !word.ship().equals(ship)) {
            return false;
        }
        word = word.withLookFrom(lookFrom);
        return true;
    }

    /**
     * Forgets the kept word for {@code newer}, a whole word on the same player's hold that comes after it (it replaces it, or ends the
     * wait), and hands {@code newer} back carrying the kept word's {@code lookFrom} if both are for one ship and {@code newer} has none:
     * the crossing's look is not dropped by a later word on the same hold (the reviewer of reheld-crew-look).
     */
    HeldStatePayload replaceWith(HeldStatePayload newer) {
        HeldStatePayload kept = word;
        clear();
        if (kept != null && kept.lookFrom() != null && newer.lookFrom() == null && newer.held() && kept.ship().equals(newer.ship())) {
            return newer.withLookFrom(kept.lookFrom());
        }
        return newer;
    }

    /** The kept word as a line for the readouts: its ship, how long it has waited, and the orientation a crossing's turn starts from. */
    String line() {
        if (word == null) {
            return "no hold word waiting";
        }
        String look = word.lookFrom() == null ? "none" : String.format(java.util.Locale.ROOT, "(%.3f, %.3f, %.3f, %.3f)",
                word.lookFrom().x(), word.lookFrom().y(), word.lookFrom().z(), word.lookFrom().w());
        return "hold word waiting " + waited + " of " + MOST_WAIT + " ticks for ship " + word.ship().toString().substring(0, 8) + ", lookFrom " + look;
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
