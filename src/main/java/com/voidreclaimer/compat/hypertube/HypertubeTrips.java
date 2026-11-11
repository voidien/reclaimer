package com.voidreclaimer.compat.hypertube;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import net.minecraft.world.entity.Entity;

/**
 * Create: Hypertubes carries a body through its tubes by setting its position each tick, on both sides, and marks the trip with the
 * persistent-data boolean {@value #TRIP} (its {@code TravelConstants.TRAVEL_TAG}), synced to the clients that see the body. While it is
 * set the body is {@linkplain CarriedEntities carried}, so our flight, speed check and held-body frames leave it alone. Soft compat: the
 * flag is read by name, nothing of Hypertubes' is compiled against (docs/design/ships-and-stations.md), and with Hypertubes absent it
 * is never set.
 */
public final class HypertubeTrips {
    /** Hypertubes' trip flag, checked against version 0.6.0's {@code TravelConstants}. */
    public static final String TRIP = "hypertube_travel";

    private HypertubeTrips() {}

    public static void init() {
        CarriedEntities.register(VoidReclaimer.id("hypertube_trip"), HypertubeTrips::onTrip);
    }

    static boolean onTrip(Entity entity) {
        return entity.getPersistentData().getBoolean(TRIP);
    }
}
