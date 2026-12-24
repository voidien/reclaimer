package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.VesselCallsPayload;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

/** What each vessel with its transponder on calls itself, as the server last sent it ({@link VesselCallsPayload}): a contact's name on the HUD. */
public final class VesselCalls {
    private static Map<UUID, String> names = Map.of();

    static {
        ClientResets.registerSent("vessel names", () -> names.size(), () -> names.isEmpty() ? "no vessel calls itself anything" : null, () -> names = Map.of());
    }

    private VesselCalls() {}

    public static void onCalls(VesselCallsPayload payload) {
        names = payload.names();
    }

    /** The name the vessel {@code id} gives out, or null. */
    @Nullable
    static String of(UUID id) {
        return names.get(id);
    }
}
