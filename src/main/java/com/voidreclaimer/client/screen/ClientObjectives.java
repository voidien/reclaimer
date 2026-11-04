package com.voidreclaimer.client.screen;

import com.voidreclaimer.network.ObjectivesPayload;
import java.util.List;

/** The player's next objectives, as the server last sent them ({@link ObjectivesPayload}), for the Logs tab's panel. */
public final class ClientObjectives {
    private static volatile List<ObjectivesPayload.Entry> current = List.of();

    private ClientObjectives() {}

    /** Installed as {@link ObjectivesPayload#clientHandler}. */
    public static void set(ObjectivesPayload payload) {
        current = payload.objectives();
    }

    public static List<ObjectivesPayload.Entry> current() {
        return current;
    }
}
