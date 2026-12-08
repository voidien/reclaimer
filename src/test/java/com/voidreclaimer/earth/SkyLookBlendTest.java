package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SkyLookBlendTest {
    @Test
    void theThreeErasAreTheStopsOfTheBlend() {
        assertEquals(SkyLook.of(SkyEra.RUINED), SkyLook.blend(0f));
        assertEquals(SkyLook.of(SkyEra.HEALING), SkyLook.blend(0.5f));
        assertEquals(SkyLook.of(SkyEra.RESTORED), SkyLook.blend(1f));
    }

    @Test
    void everyRestoredSectorThinsTheSmog() {
        float last = SkyLook.blend(0f).fogFar();
        for (int count = 1; count <= Sectors.COUNT; count++) {
            float fogFar = SkyLook.blend(count / (float) Sectors.COUNT).fogFar();
            assertTrue(fogFar > last, "sector " + count + ": " + fogFar + " after " + last);
            last = fogFar;
        }
    }

    @Test
    void cloudsComeBackPartWayToHealing() {
        assertFalse(SkyLook.blend(1 / 16f).clouds());
        assertTrue(SkyLook.blend(5 / 16f).clouds());
    }

    /** The Dyson swarm in Earth's sky: faint through the smog, clearer with each era, never quite as clear as from deep space. */
    @Test
    void theSwarmShowsMoreThroughTheAirAsTheSkyHeals() {
        float ruined = SkyLook.of(SkyEra.RUINED).spaceAlpha();
        float healing = SkyLook.of(SkyEra.HEALING).spaceAlpha();
        float restored = SkyLook.of(SkyEra.RESTORED).spaceAlpha();
        assertTrue(ruined > 0f && ruined <= 0.4f, "ruined " + ruined);
        assertTrue(healing > ruined, "healing " + healing + " after ruined " + ruined);
        assertTrue(restored > healing && restored < 1f, "restored " + restored + " after healing " + healing);
        float last = ruined;
        for (int count = 1; count <= Sectors.COUNT; count++) {
            float alpha = SkyLook.blend(count / (float) Sectors.COUNT).spaceAlpha();
            assertTrue(alpha > last, "sector " + count + ": " + alpha + " after " + last);
            last = alpha;
        }
    }
}
