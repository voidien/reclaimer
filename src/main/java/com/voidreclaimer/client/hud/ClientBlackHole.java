package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.BlackHoleNearPayload;

/**
 * The black hole the server last said is near the local player ({@link BlackHoleNearPayload}), for the pilot's HUD (black holes Phase 2).
 * The server sends it only on a change, so this holds the last word until the next; leaving the world forgets it.
 */
public final class ClientBlackHole {
    private static volatile BlackHoleNearPayload last = BlackHoleNearPayload.NONE;
    /** Whether {@link #last} is the debug command's made-up hole, which the server knows nothing of. */
    private static volatile boolean madeUp;

    static {
        ClientResets.register("black hole near", () -> last.near() ? 1 : 0, ClientBlackHole::reset);
    }

    private ClientBlackHole() {}

    /** Installed as {@link BlackHoleNearPayload#clientHandler}. */
    public static void onNear(BlackHoleNearPayload payload) {
        madeUp = false;
        last = payload;
    }

    /**
     * {@code /vrphoto blackhole}: a made-up hole, as if the server had told it. Its pull draws this client's flight, but its fall is held
     * to the top speed ({@code BlackHoleGravity.clientHoleMadeUp}), as the server knows of no black hole there.
     */
    public static void onMadeUp(BlackHoleNearPayload payload) {
        madeUp = payload.near();
        last = payload;
    }

    /** Whether the hole held is the made-up one. */
    public static boolean madeUp() {
        return madeUp && last.near();
    }

    /** The last word, or {@link BlackHoleNearPayload#NONE} before any. */
    public static BlackHoleNearPayload get() {
        return last;
    }

    static void reset() {
        madeUp = false;
        last = BlackHoleNearPayload.NONE;
    }
}
