package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LightningTest {
    @Test
    void aStormStrikesMoreOftenTheStrongerItIsAndTheMoreRuinIsLeft() {
        assertEquals(1.0 / 20, Lightning.chance(1f, 1f, 20), 1e-9);
        assertEquals(0.5 / 20, Lightning.chance(0.5f, 1f, 20), 1e-9);
        assertEquals(0.25 / 20, Lightning.chance(1f, 0.25f, 20), 1e-9);
        assertTrue(Lightning.chance(1f, 1f, 10) > Lightning.chance(1f, 1f, 20), "a shorter wait strikes more often");
    }

    @Test
    void noRuinNoStrengthOrNoWaitMeansNoStrike() {
        assertEquals(0.0, Lightning.chance(1f, 0f, 20));
        assertEquals(0.0, Lightning.chance(0f, 1f, 20));
        assertEquals(0.0, Lightning.chance(1f, 1f, 0));
        assertEquals(0.0, Lightning.chance(Float.NaN, 1f, 20));
        assertEquals(1.0, Lightning.chance(4f, 1f, 1), "a chance is never above one");
    }

    @Test
    void aStrikeLandsOnlyOverTheRuinedPlanet() {
        int x = Sectors.minX(5) + 10;
        int z = Sectors.minZ(5) + 10;
        assertTrue(Lightning.strikesAt(SectorMap.NONE, x, z));
        assertFalse(Lightning.strikesAt(SectorMap.NONE.with(5), x, z), "a restored sector has no storms");
        assertTrue(Lightning.strikesAt(SectorMap.NONE.with(6), x, z), "another sector restored changes nothing here");
        assertFalse(Lightning.strikesAt(SectorMap.NONE, RuinedTerrain.HALF + 40, 0), "off the planet");
    }

    @Test
    void aSpotIsWithinReachAcrossAndAtItsHeight() {
        RandomSource random = RandomSource.create(7);
        Vec3 around = new Vec3(100.5, 140.0, -60.5);
        double farthest = 0.0;
        for (int i = 0; i < 2000; i++) {
            Vec3 spot = Lightning.spot(around, 64.0, random);
            assertEquals(around.y, spot.y);
            double across = Math.hypot(spot.x - around.x, spot.z - around.z);
            assertTrue(across <= 64.0 + 1e-9, "spot " + spot + " is " + across + " across");
            farthest = Math.max(farthest, across);
        }
        assertTrue(farthest > 56.0, "spots reach out to the edge, not only near the middle: " + farthest);
    }
}
