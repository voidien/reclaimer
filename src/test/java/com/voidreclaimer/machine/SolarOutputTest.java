package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SolarOutputTest {
    @Test
    void deepSpaceSunGivesFullOutput() {
        assertEquals(1f, SolarOutput.share(SolarOutput.FULL_SKY_LIGHT));
        assertEquals(128f, SolarOutput.capacityPerRpm(SolarOutput.FULL_SKY_LIGHT, 128, 16) * 16, 1e-4);
    }

    @Test
    void brighterLightGivesNoMore() {
        assertEquals(1f, SolarOutput.share(15));
    }

    @Test
    void dimLightGivesLessInProportion() {
        assertEquals(0.5f, SolarOutput.share(5), 1e-6);
        assertEquals(64f, SolarOutput.capacityPerRpm(5, 128, 16) * 16, 1e-4);
        assertEquals(16f, SolarOutput.speed(1, 16));
    }

    @Test
    void darknessGivesNothing() {
        assertEquals(0f, SolarOutput.share(0));
        assertEquals(0f, SolarOutput.share(-3));
        assertEquals(0f, SolarOutput.speed(0, 16));
        assertEquals(0f, SolarOutput.capacityPerRpm(0, 128, 16));
    }

    /** The readout's SU: the light's share of full, whole (first-hour pass, 2026-11-21: Jade now says what a tracker makes). */
    @Test
    void theStressReadIsTheLightsShareOfFull() {
        assertEquals(256, SolarOutput.stress(SolarOutput.FULL_SKY_LIGHT, 256));
        assertEquals(2048, SolarOutput.stress(15, 2048), "brighter light gives no more");
        assertEquals(128, SolarOutput.stress(5, 256));
        assertEquals(77, SolarOutput.stress(3, 256), "76.8 rounds to 77");
        assertEquals(0, SolarOutput.stress(0, 256));
    }

    @Test
    void noSpeedMeansNoCapacity() {
        assertEquals(0f, SolarOutput.capacityPerRpm(10, 128, 0));
    }
}
