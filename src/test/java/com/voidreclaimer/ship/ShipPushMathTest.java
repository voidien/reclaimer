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

    @Test
    void aLandingIsAsFastAsItsFallAndNoFasterThanDragAllows() {
        assertEquals(0.4, ShipPushMath.landingSpeed(1.0, 0.08), 1e-9, "a block's fall at normal gravity");
        assertTrue(ShipPushMath.landingSpeed(1.25, 0.08) * 20.0 < 10.0, "a jump lands under the default bodyLandSpeed");
        assertEquals(4.0, ShipPushMath.landingSpeed(100_000.0, 0.08), 1e-9, "drag stops a long fall at pull / 0.02");
        assertEquals(0.0, ShipPushMath.landingSpeed(0.0, 0.08), 1e-9);
        assertEquals(0.0, ShipPushMath.landingSpeed(5.0, 0.0), 1e-9, "no pull, no fall");
        assertEquals(0.0, ShipPushMath.landingSpeed(Double.NaN, 0.08), 1e-9);
        assertEquals(0.5, ShipPushMath.landingSpeed(1.0, 0.08, 0.3), 1e-9, "begun at 0.3: the squares add");
        assertEquals(0.4, ShipPushMath.landingSpeed(1.0, 0.08, Double.NaN), 1e-9);
        assertEquals(5.0, ShipPushMath.landingSpeed(100.0, 0.08, 5.0), 1e-9, "a body that came faster than drag allows is not sped up");
    }

    @Test
    void aMobWeighsItsBoxsVolume() {
        assertEquals(0.9 * 0.9 * 1.4, ShipPushMath.mobMass(0.9, 1.4, 1.0), 1e-9, "a cow");
        assertEquals(2.0 * 0.6 * 0.6 * 1.95, ShipPushMath.mobMass(0.6, 1.95, 2.0), 1e-9, "a zombie at twice the number");
        assertEquals(0.0, ShipPushMath.mobMass(0.9, 1.4, 0.0), 1e-9, "0 stops mobs pushing");
        assertEquals(0.0, ShipPushMath.mobMass(Double.NaN, 1.4, 1.0), 1e-9);
        assertEquals(0.0, ShipPushMath.mobMass(0.9, -1.0, 1.0), 1e-9);
    }
}
