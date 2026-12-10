package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.PinPlacesPayload;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.phys.Vec3;

/**
 * The client's copy of where each HUD pin is in the world, as the server last sent it ({@link PinPlacesPayload}, the Control Panel plan's
 * PR 49): the point a pin whose ship this client does not see is drawn at ({@link PinnedBlockSource}). Each payload replaces it whole.
 *
 * <p>Emptied only on leaving the world ({@link ClientResets}), never on a respawn or a change of dimension: the server's record of what it
 * sent ({@code marks/PinPlaces}) lives until the player leaves too, and it sends only when a point moves, so a copy dropped on a respawn
 * would leave a still block's pin with no far point until a relog (CP 49's review, S1). A pin in another dimension is simply not drawn.
 */
public final class ClientPinPlaces {
    private static volatile Map<GlobalPos, Vec3> places = Map.of();
    private static volatile boolean received;

    static {
        ClientResets.registerSent("pin places", () -> places.size(), () -> received ? null : "none sent yet", ClientPinPlaces::clear);
    }

    private ClientPinPlaces() {}

    /** The payload's handler: the server's whole list, replacing the last one. */
    public static void onPlaces(PinPlacesPayload payload) {
        Map<GlobalPos, Vec3> next = new HashMap<>();
        for (PinPlacesPayload.Place place : payload.places()) {
            next.put(place.place(), place.world());
        }
        places = Map.copyOf(next);
        received = true;
    }

    /** Where the server last said the pin at {@code place} is in the world, or null when it sent none. */
    @Nullable
    public static Vec3 at(GlobalPos place) {
        return places.get(place);
    }

    /** How many pins the server gave a point for. */
    public static int size() {
        return places.size();
    }

    static void clear() {
        places = Map.of();
        received = false;
    }
}
