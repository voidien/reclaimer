package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** How long a portal leaves a ship alone, from the time the ship keeps in its own save ({@link ShipPortalTravel#left}). */
class PortalCooldownTest {
    @Test
    void aShipCoolsDownUntilItsTime() {
        assertEquals(ShipPortalTravel.COOLDOWN_TICKS, ShipPortalTravel.left(5_000 + ShipPortalTravel.COOLDOWN_TICKS, 5_000));
        assertEquals(1, ShipPortalTravel.left(5_001, 5_000));
        assertEquals(0, ShipPortalTravel.left(5_000, 5_000));
        assertEquals(0, ShipPortalTravel.left(4_000, 5_000));
        assertEquals(0, ShipPortalTravel.left(0, 5_000), "a ship that never crossed");
    }

    /** After a crash the world's clock can start again from before the ship's cooldown was set: no portal took it for minutes. */
    @Test
    void aTimeFurtherOffThanACooldownLastsIsFromBeforeACrashAndCountsForNothing() {
        assertEquals(0, ShipPortalTravel.left(5_000 + ShipPortalTravel.COOLDOWN_TICKS + 1, 5_000));
        assertEquals(0, ShipPortalTravel.left(9_000, 5_000));
    }
}
