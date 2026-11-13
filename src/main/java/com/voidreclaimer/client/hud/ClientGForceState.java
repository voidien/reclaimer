package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.GForceStatePayload;

/**
 * What the server last said the player's body feels ({@link GForceStatePayload}), for the HUD's G-force meter (G-force, step 4). The
 * server sends it only on a change, so this holds the last word until the next; leaving the world forgets it.
 */
public final class ClientGForceState {
    private static volatile GForceStatePayload last = GForceStatePayload.NONE;

    static {
        ClientResets.register("g-force state", () -> last == GForceStatePayload.NONE ? 0 : 1, () -> last = GForceStatePayload.NONE);
    }

    private ClientGForceState() {}

    /** Installed as {@link GForceStatePayload#clientHandler}. */
    public static void onState(GForceStatePayload payload) {
        last = payload;
    }

    /** The last word, or {@link GForceStatePayload#NONE} before any. */
    public static GForceStatePayload get() {
        return last;
    }
}
