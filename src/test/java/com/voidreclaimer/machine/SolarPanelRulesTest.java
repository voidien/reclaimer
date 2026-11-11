package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SolarPanelRulesTest {
    @Test
    void deepSpaceSunMakesTheFullAmount() {
        assertEquals(10, SolarPanelRules.gain(SolarOutput.FULL_SKY_LIGHT, 10));
        assertEquals(10, SolarPanelRules.gain(15, 10), "brighter light made more than full");
    }

    @Test
    void dimLightMakesLessAndDarkNone() {
        assertEquals(5, SolarPanelRules.gain(5, 10));
        assertEquals(0, SolarPanelRules.gain(0, 10));
        assertEquals(0, SolarPanelRules.gain(10, -4));
    }

    @Test
    void theBufferFillsToItsCapacity() {
        assertEquals(30, SolarPanelRules.charge(20, 10, 4_000));
        assertEquals(4_000, SolarPanelRules.charge(3_995, 10, 4_000));
        assertEquals(4_000, SolarPanelRules.charge(Integer.MAX_VALUE, 10, 4_000));
        assertEquals(0, SolarPanelRules.charge(-50, 0, 4_000));
    }

    @Test
    void aTurnedPanelMakesLess() {
        assertEquals(1f, SolarPanelRules.facing(1.0));
        assertEquals(0.5f, SolarPanelRules.facing(Math.cos(Math.toRadians(60))), 1e-6);
        assertEquals(0f, SolarPanelRules.facing(0.0));
        assertEquals(0f, SolarPanelRules.facing(-1.0), "an upside-down panel faced the sky");
        assertEquals(5, SolarPanelRules.gain(10, 10, 0.5f));
        assertEquals(0, SolarPanelRules.gain(10, 10, 0f));
        assertEquals(10, SolarPanelRules.gain(10, 10, 3f), "facing over 1 made more than full");
    }
}
