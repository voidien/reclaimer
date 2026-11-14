package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.BlackHoleNearPayload;

/**
 * The black hole the server last said is near the local player ({@link BlackHoleNearPayload}), for the pilot's HUD (black holes Phase 2).
 * The server sends it only on a change, so this holds the last word until the next; leaving the world forgets it.
 */
public final class ClientBlackHole {
    private static volatile BlackHoleNearPayload last = BlackHoleNearPayload.NONE;

    static {
        ClientResets.register("black hole near", () -> last.near() ? 1 : 0, ClientBlackHole::reset);
    }

    private ClientBlackHole() {}

    /** Installed as {@link BlackHoleNearPayload#clientHandler}; also {@code /vrphoto blackhole}. */
    public static void onNear(BlackHoleNearPayload payload) {
        last = payload;
    }

    /** The last word, or {@link BlackHoleNearPayload#NONE} before any. */
    public static BlackHoleNearPayload get() {
        return last;
    }

    static void reset() {
        last = BlackHoleNearPayload.NONE;
    }
}
