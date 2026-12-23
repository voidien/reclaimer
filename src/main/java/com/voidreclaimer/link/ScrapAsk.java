package com.voidreclaimer.link;

import java.util.UUID;
import javax.annotation.Nullable;

/**
 * The parked body a player was last asked about scrapping, and when (the owner's answer of 2026-12-22): Shift is also the key that flies down,
 * so one sneaking click only asks, and a second on the same body in time scraps it. On the player and never saved. Pure.
 *
 * @param body the body asked about, or null for none
 * @param at   the game time it was asked
 */
public record ScrapAsk(@Nullable UUID body, long at) {
    public static final ScrapAsk NONE = new ScrapAsk(null, 0L);
    /** Ticks a first click waits for the second: three seconds, as leaving a shell and breaking down an artifact wait. */
    static final int WINDOW_TICKS = 60;

    /** Whether a click on {@code clicked} at {@code now} is the second one. */
    boolean confirmedBy(UUID clicked, long now) {
        return clicked.equals(body) && now >= at && now - at <= WINDOW_TICKS;
    }
}
