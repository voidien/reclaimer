package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.GForceStatePayload;

/**
 * What the server last said the player's body feels ({@link GForceStatePayload}), for the HUD's G-force meter (G-force, step 4). The
 * server sends it only on a change, so this holds the last word until the next; leaving the world forgets it. It also keeps the highest
 * reading told since the meter last took it ({@link #takeHighest}), so a crash's one-tick spike is not lost when a later word lands before
 * the client's next tick.
 */
public final class ClientGForceState {
    private static volatile GForceStatePayload last = GForceStatePayload.NONE;
    /** The highest reading told since {@link #takeHighest} last ran; only meaningful while {@link #toldSince}. */
    private static float highest;
    private static boolean toldSince;

    static {
        ClientResets.register("g-force state", () -> last == GForceStatePayload.NONE ? 0 : 1, ClientGForceState::reset);
    }

    private ClientGForceState() {}

    /** Installed as {@link GForceStatePayload#clientHandler}; also {@code /vrphoto gforce}. */
    public static void onState(GForceStatePayload payload) {
        highest = toldSince ? Math.max(highest, payload.reading()) : payload.reading();
        toldSince = true;
        last = payload;
    }

    /** The last word, or {@link GForceStatePayload#NONE} before any. */
    public static GForceStatePayload get() {
        return last;
    }

    /** The highest reading told since the last call, or the last word's when nothing came since; once a client tick, by the meter. */
    public static float takeHighest() {
        float taken = toldSince ? highest : last.reading();
        toldSince = false;
        return taken;
    }

    static void reset() {
        last = GForceStatePayload.NONE;
        highest = 0f;
        toldSince = false;
    }
}
