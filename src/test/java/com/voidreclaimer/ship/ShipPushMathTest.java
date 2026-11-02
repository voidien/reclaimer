package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShipPushMathTest {
    @Test
    void aBodyLosesNearlyAllAgainstAHeavyShipAndLittleAgainstALightOne() {
        assertEquals(0.99, ShipPushMath.bodyLoses(100.0, 9900.0), 1e-9);
        assertEquals(0.01, ShipPushMath.bodyLoses(9900.0, 100.0), 1e-9);
        assertEquals(1.0, ShipPushMath.bodyLoses(0.0, 100.0), 1e-9, "a body that counts for nothing loses it all");
        assertEquals(0.0, ShipPushMath.bodyLoses(100.0, 0.0), 1e-9, "nothing to hit");
    }

    @Test
    void aHitGivesALightShipOnlyItsShare() {
        double light = 120.0;
        assertEquals(30.0, ShipPushMath.pushMass(700.0, light, 0.25), 1e-9);
        double heavy = 10_000.0;
        assertEquals(ShipPushMath.shared(700.0, heavy), ShipPushMath.pushMass(700.0, heavy, 0.25), 1e-9, "the cap only touches light ships");
    }

    @Test
    void sharedIsNeverMoreThanEither() {
        assertTrue(ShipPushMath.shared(10.0, 1000.0) < 10.0);
        assertEquals(0.0, ShipPushMath.shared(0.0, 1000.0), 1e-9);
    }
}
