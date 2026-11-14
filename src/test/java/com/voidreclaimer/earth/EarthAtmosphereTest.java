package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EarthAtmosphereTest {
    @Test
    void airThickensFromThinToFullAsThePlanetHeals() {
        assertEquals(0.5, EarthAtmosphere.airShare(0f, 0.5), 1e-9);
        assertEquals(0.75, EarthAtmosphere.airShare(0.5f, 0.5), 1e-9);
        assertEquals(1.0, EarthAtmosphere.airShare(1f, 0.5), 1e-9);
        assertEquals(1.0, EarthAtmosphere.airShare(0f, 1.0), 1e-9, "a setting of 1 keeps the air full");
    }

    @Test
    void thinAirGivesBackTheDragItWouldNotHaveTaken() {
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(0.09, 1.0, 0.05), 1e-12, "full air gives nothing back");
        assertEquals(Math.exp(0.045), EarthAtmosphere.dragGiveBack(0.09, 0.5, 1.0), 1e-12);
        // Twenty steps of Sable's drag and the give-back: half the drag in half the air, as measured at 9% a second.
        double speed = 5.0;
        for (int step = 0; step < 20; step++) {
            speed *= Math.exp(-0.09 * 0.05) * EarthAtmosphere.dragGiveBack(0.09, 0.5, 0.05);
        }
        assertEquals(5.0 * Math.exp(-0.045), speed, 1e-9);
        assertEquals(Math.exp(0.09), EarthAtmosphere.dragGiveBack(0.09, 0.0, 1.0), 1e-12, "no air gives back all of it");
        assertEquals(Math.exp(0.09), EarthAtmosphere.dragGiveBack(0.09, -3.0, 1.0), 1e-12, "a share under 0 counts as none");
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(0.09, 7.0, 1.0), 1e-12, "a share over 1 counts as full");
    }

    @Test
    void noDragOrNoTimeGivesNothingBack() {
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(0.0, 0.5, 1.0));
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(-0.1, 0.5, 1.0));
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(Double.NaN, 0.5, 1.0));
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(Double.POSITIVE_INFINITY, 0.5, 1.0));
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(0.09, Double.NaN, 1.0));
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(0.09, 0.5, 0.0));
        assertEquals(1.0, EarthAtmosphere.dragGiveBack(0.09, 0.5, Double.NaN));
    }

    @Test
    void everyRestoredSectorThinsTheDrizzle() {
        SectorMap map = SectorMap.NONE;
        float last = EarthAtmosphere.drizzle(map, 0, 0);
        assertEquals(1f, last);
        for (int sector = 0; sector < Sectors.COUNT; sector++) {
            if (sector == Sectors.at(0, 0)) {
                continue;
            }
            map = map.with(sector);
            float now = EarthAtmosphere.drizzle(map, 0, 0);
            assertTrue(now < last, "sector " + sector);
            last = now;
        }
    }

    @Test
    void restoredGroundIsDryAtOnce() {
        SectorMap one = SectorMap.NONE.with(Sectors.at(0, 0));
        assertEquals(0f, EarthAtmosphere.drizzle(one, 0, 0));
        assertEquals(15 / 16f, EarthAtmosphere.drizzle(one, 300, 300));
    }

    @Test
    void offThePlanetItFallsLikeAnywhereUnrestored() {
        assertEquals(1f, EarthAtmosphere.drizzle(SectorMap.NONE, 900, 900));
    }

    @Test
    void wearIsTheRatePerMinuteOverSixty() {
        assertEquals(0.0001f, EarthAtmosphere.wearPerSecond(1f, 0.006), 1e-7f);
        assertEquals(0.00005f, EarthAtmosphere.wearPerSecond(0.5f, 0.006), 1e-7f);
        assertEquals(0f, EarthAtmosphere.wearPerSecond(0f, 0.006));
    }

    @Test
    void anyDrizzleDrawsADropAndNoneDrawsNone() {
        assertEquals(0, EarthAtmosphere.drops(0f, 14));
        assertEquals(1, EarthAtmosphere.drops(0.01f, 14));
        assertEquals(14, EarthAtmosphere.drops(1f, 14));
        assertEquals(0, EarthAtmosphere.drops(0f, 0));
    }
}
