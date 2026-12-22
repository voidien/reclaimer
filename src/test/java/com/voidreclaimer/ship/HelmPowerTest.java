package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When a Helm says it has no power to charge a pilot with ({@link HelmPower#outOfPower}). */
class HelmPowerTest {
    @Test
    void anEmptyHelmThatChargesForForgeEnergySaysSo() {
        assertTrue(HelmPower.outOfPower(0, 3.0, 10.0));
        assertFalse(HelmPower.outOfPower(1, 3.0, 10.0), "one Forge Energy still charges a little");
    }

    @Test
    void oneThatChargesForFreeNeedsNoPower() {
        assertFalse(HelmPower.outOfPower(0, 3.0, 0.0));
    }

    @Test
    void oneThatChargesNoOneHasNothingToSay() {
        assertFalse(HelmPower.outOfPower(0, 0.0, 10.0));
        assertFalse(HelmPower.outOfPower(0, 0.0, 0.0));
    }
}
