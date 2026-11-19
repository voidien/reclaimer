package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.earth.SkyEra;
import org.junit.jupiter.api.Test;

class GreenhouseRulesTest {
    @Test
    void deepSpacesSunIsFullAndLessLightGivesLess() {
        assertEquals(1f, GreenhouseRules.sun(SolarOutput.FULL_SKY_LIGHT, 1f, 1f), 1e-6f);
        assertEquals(1f, GreenhouseRules.sun(15, 1f, 1f), 1e-6f, "brighter than full sun gave more");
        assertEquals(0.5f, GreenhouseRules.sun(5, 1f, 1f), 1e-6f);
        assertEquals(0f, GreenhouseRules.sun(0, 1f, 1f), 1e-6f, "the dark gave oxygen");
        assertEquals(0.5f, GreenhouseRules.sun(10, 0.5f, 1f), 1e-6f, "a ship turned half away gave full sun");
        assertEquals(0.25f, GreenhouseRules.sun(10, 1f, 0.25f), 1e-6f, "the planet's share was left out");
    }

    @Test
    void ruinedEarthIsDimAndARestoredOneIsFull() {
        assertEquals(0.25f, GreenhouseRules.planet(SkyEra.RUINED, 0.25, 0.5), 1e-6f);
        assertEquals(0.5f, GreenhouseRules.planet(SkyEra.HEALING, 0.25, 0.5), 1e-6f);
        assertEquals(1f, GreenhouseRules.planet(SkyEra.RESTORED, 0.25, 0.5), 1e-6f);
        assertEquals(1f, GreenhouseRules.planet(SkyEra.RUINED, 4.0, 0.5), 1e-6f, "a share over one was kept");
    }

    @Test
    void aSecondUsesWaterForTheOxygenItMakes() {
        assertEquals(new GreenhouseRules.Second(25, 25), GreenhouseRules.second(1f, 25, 25, 1000, 1000));
        assertEquals(new GreenhouseRules.Second(13, 13), GreenhouseRules.second(0.5f, 25, 25, 1000, 1000), "half the sun");
        assertEquals(GreenhouseRules.Second.NONE, GreenhouseRules.second(1f, 25, 25, 24, 1000), "made oxygen short of water");
        assertEquals(GreenhouseRules.Second.NONE, GreenhouseRules.second(0f, 25, 25, 1000, 1000), "made oxygen in the dark");
        assertEquals(GreenhouseRules.Second.NONE, GreenhouseRules.second(1f, 25, 25, 1000, 0), "made oxygen with a full tank");
        assertEquals(new GreenhouseRules.Second(10, 10), GreenhouseRules.second(1f, 25, 25, 1000, 10), "did not fill the tank to the top");
        assertEquals(new GreenhouseRules.Second(0, 25), GreenhouseRules.second(1f, 25, 0, 0, 1000), "a pack's free oxygen needed water");
    }
}
