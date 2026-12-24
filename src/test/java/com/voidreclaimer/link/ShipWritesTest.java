package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.asteroid.Fracture;
import com.voidreclaimer.discovery.comet.CometDiscovery;
import com.voidreclaimer.discovery.shower.RockShowerDiscovery;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What is worth writing at once ({@link ShipWrites}): with drifting rock counted, one player in flight had every ship written every five seconds. */
class ShipWritesTest {
    @Test
    void rockIsNotWorthAWrite() {
        for (String rock : List.of(AsteroidTugBlockEntity.ROCK_NAME, Fracture.PIECE_NAME, DriftingRocks.NAME, RockShowerDiscovery.NAME, CometDiscovery.NAME)) {
            assertTrue(ShipWrites.isRock(rock), rock);
        }
    }

    @Test
    void aShipIs() {
        assertFalse(ShipWrites.isRock(null));
        assertFalse(ShipWrites.isRock("Rocinante"));
    }
}
