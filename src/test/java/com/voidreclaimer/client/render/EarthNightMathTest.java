package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * Ruined Earth's night ({@link EarthNightMath}): the swarm's band shows only at night and only with a swarm, brightest opposite the
 * sun; restored sectors under the mirrors keep their sky light after sunset, eased over a sector line, and the lift is what
 * vanilla's lightmap draws with the lighter sky.
 */
class EarthNightMathTest {
    private static final float NOON = 0f;
    private static final float SUNSET = 0.25f;
    private static final float MIDNIGHT = 0.5f;
    /** Ruined Earth's fixed time, 4000 ticks, as vanilla turns it into a time of day. */
    private static final float EARTH_FIXED = 0.9388f;

    @Test
    void theBandShowsByNightAloneAndFadesInAtDusk() {
        assertEquals(0f, EarthNightMath.night(NOON));
        assertEquals(0f, EarthNightMath.night(EARTH_FIXED), "Ruined Earth's own fixed morning has no night");
        assertEquals(1f, EarthNightMath.night(MIDNIGHT), 1e-6f);
        float dusk = EarthNightMath.night(SUNSET);
        assertTrue(dusk > 0f && dusk < 1f, "sunset is part way: " + dusk);
        assertTrue(EarthNightMath.night(0.3f) > dusk, "it darkens on after sunset");
        assertEquals(0f, EarthNightMath.bandAlpha(NOON, 500, 1f));
        assertEquals(EarthNightMath.BAND_ALPHA, EarthNightMath.bandAlpha(MIDNIGHT, 500, 1f), 1e-6f);
    }

    @Test
    void theBandGrowsWithTheSwarmAndTheClearingAir() {
        assertEquals(0f, EarthNightMath.bandAlpha(MIDNIGHT, 0, 1f), "no swarm, no band");
        assertEquals(EarthNightMath.BAND_ALPHA / 2f, EarthNightMath.bandAlpha(MIDNIGHT, 250, 1f), 1e-6f);
        assertEquals(EarthNightMath.BAND_ALPHA, EarthNightMath.bandAlpha(MIDNIGHT, 5000, 1f), 1e-6f, "no brighter past a full swarm");
        assertEquals(EarthNightMath.BAND_ALPHA * 0.3f, EarthNightMath.bandAlpha(MIDNIGHT, 500, 0.3f), 1e-6f, "through the ruined air");
    }

    @Test
    void theBandIsBrightestOppositeTheSun() {
        assertEquals(1f, EarthNightMath.bandAlong((float) Math.PI), 1e-6f);
        assertEquals(0.3f, EarthNightMath.bandAlong(0f), 1e-6f);
        assertTrue(EarthNightMath.bandAlong(2f) > EarthNightMath.bandAlong(1f));
    }

    @Test
    void aRestoredSectorIsLitAndTheLightEasesOverItsEdge() {
        int sector = 5;
        SectorMap map = SectorMap.NONE.with(sector);
        double midX = Sectors.minX(sector) + Sectors.SIZE / 2.0;
        double midZ = Sectors.minZ(sector) + Sectors.SIZE / 2.0;
        assertEquals(1f, EarthNightMath.restoredNear(map, midX, midZ));
        assertEquals(0f, EarthNightMath.restoredNear(SectorMap.NONE, midX, midZ));
        float edge = EarthNightMath.restoredNear(map, Sectors.minX(sector), midZ);
        assertTrue(edge > 0.3f && edge < 0.7f, "half lit on the line: " + edge);
        assertEquals(0f, EarthNightMath.restoredNear(map, Sectors.minX(sector) - 40, midZ), "dark well outside it");
        assertEquals(1f, EarthNightMath.lit(1f, 500));
        assertEquals(0f, EarthNightMath.lit(1f, 0), "no mirrors, no light");
        assertEquals(0f, EarthNightMath.lit(0f, 500), "unrestored ground stays dark");
    }

    @Test
    void theLiftIsWhatVanillasLightmapDrawsWithTheLighterSky() {
        float night = 0.2f;
        float lit = 0.8f;
        float brightness = 0.6f;
        Vector3f atNight = vanillaSkyPart(night, brightness);
        Vector3f lifted = new Vector3f(atNight);
        EarthNightMath.lift(lifted, night, lit, brightness * (night * 0.95f + 0.05f));
        Vector3f expected = vanillaSkyPart(lit, brightness);
        assertEquals(expected.x, lifted.x, 1e-5f);
        assertEquals(expected.y, lifted.y, 1e-5f);
        assertEquals(expected.z, lifted.z, 1e-5f);

        Vector3f day = vanillaSkyPart(1f, brightness);
        Vector3f same = new Vector3f(day);
        EarthNightMath.lift(same, 1f, EarthNightMath.litSkyDarken(1f, 1f), brightness);
        assertEquals(day, same, "never darker by day");
        assertEquals(EarthNightMath.LIT_SKY_DARKEN, EarthNightMath.litSkyDarken(0.2f, 1f), 1e-6f);
        assertEquals(0.2f, EarthNightMath.litSkyDarken(0.2f, 0f), 1e-6f);
    }

    @Test
    void theDomeDarkensAtNightButLessOverLitGround() {
        assertEquals(0f, EarthNightMath.domeNight(NOON, 0f));
        assertEquals(1f, EarthNightMath.domeNight(MIDNIGHT, 0f), 1e-6f);
        assertEquals(1f - EarthNightMath.LIT_DOME_SHARE, EarthNightMath.domeNight(MIDNIGHT, 1f), 1e-6f);
    }

    /** Vanilla's LightTexture for a pixel with no block light: the sky colour times the sky light, lerped 4% toward grey. */
    private static Vector3f vanillaSkyPart(float darken, float brightness) {
        float skyLight = brightness * (darken * 0.95f + 0.05f);
        float tint = darken + (1f - darken) * 0.35f;
        Vector3f c = new Vector3f(tint * skyLight, tint * skyLight, skyLight);
        return c.lerp(new Vector3f(0.75f, 0.75f, 0.75f), 0.04f);
    }
}
