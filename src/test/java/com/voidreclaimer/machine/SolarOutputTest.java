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

    @Test
    void theClearSkyIsDarkenedByTheTimeOfDayAlone() {
        assertEquals(0, SolarOutput.clearSkyDarken(0f), "noon");
        assertEquals(11, SolarOutput.clearSkyDarken(0.5f), "midnight");
        // Deep space's fixed time (12800, just after sunset) is a time of day of about 0.2507: its 15 of sky light less 5 is the
        // full sun every tracker and panel is sized to.
        assertEquals(15 - SolarOutput.FULL_SKY_LIGHT, SolarOutput.clearSkyDarken(0.2507f), "deep space");
        assertEquals(SolarOutput.clearSkyDarken(0.25f), SolarOutput.clearSkyDarken(0.75f), "dusk and dawn are alike");
    }

    @org.junit.jupiter.api.Test
    void oneStepOfShadeIsLetOffUnlessSomethingStandsNearAbove() {
        org.junit.jupiter.api.Assertions.assertEquals(15, Sunlight.letOff(14, false), "a lone block far above");
        org.junit.jupiter.api.Assertions.assertEquals(14, Sunlight.letOff(14, true), "a block close above");
        org.junit.jupiter.api.Assertions.assertEquals(13, Sunlight.letOff(12, false), "a wide roof far above still shades");
        org.junit.jupiter.api.Assertions.assertEquals(15, Sunlight.letOff(15, false), "an open sky");
        org.junit.jupiter.api.Assertions.assertEquals(0, Sunlight.letOff(0, false), "the dark stays dark");
        org.junit.jupiter.api.Assertions.assertEquals(0, Sunlight.letOff(0, true));
    }
}
