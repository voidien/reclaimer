package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RelicFieldTest {
    private static final Vec3 SPAWN = new Vec3(0.5, 64, 0.5);
    private static final int REGION = 2_000;

    private static RelicField field(long seed) {
        return new RelicField(seed, SPAWN, 400.0, REGION, 160);
    }

    @Test
    void theSameSeedGivesTheSameWrecks() {
        assertEquals(field(5L).in(3, -7), field(5L).in(3, -7));
    }

    @Test
    void anotherSeedGivesOthers() {
        assertNotEquals(field(5L).in(3, -7), field(6L).in(3, -7));
    }

    @Test
    void aWreckLiesWellInsideItsRegion() {
        RelicField field = field(99L);
        for (int rx = -12; rx <= 12; rx++) {
            for (int rz = -12; rz <= 12; rz++) {
                RelicField.Spot spot = field.in(rx, rz);
                if (spot != null) {
                    assertEquals(rx, field.regionOf(spot.at().getX() - 200));
                    assertEquals(rx, field.regionOf(spot.at().getX() + 200));
                    assertEquals(rz, field.regionOf(spot.at().getZ() - 200));
                    assertEquals(rz, field.regionOf(spot.at().getZ() + 200));
                }
            }
        }
    }

    @Test
    void nothingLiesNearSpawn() {
        for (long seed = 0; seed < 200; seed++) {
            RelicField field = field(seed);
            for (RelicField.Spot spot : field.near(0, 0, 1_500)) {
                assertTrue(field.distance(spot.at()) >= 400.0, "a wreck " + field.distance(spot.at()) + " from spawn");
            }
        }
    }

    @Test
    void aWreckStaysNearTheHeightOfSpawn() {
        RelicField field = field(3L);
        for (int rx = 2; rx < 20; rx++) {
            assertTrue(Math.abs(field.in(rx, 2).at().getY() - 64) <= 160);
        }
    }

    @Test
    void aFieldOnAPlanetKeepsToTheGround() {
        RelicField.Ground planet = new RelicField.Ground() {
            @Override
            public int surfaceY(int x, int z) {
                return 70;
            }

            @Override
            public boolean holds(int x, int z) {
                return Math.abs(x) < 512 && Math.abs(z) < 512;
            }
        };
        RelicField field = RelicField.onGround(9L, Vec3.ZERO, 0.0, 512, planet);
        assertEquals(70, field.in(0, 0).at().getY());
        assertEquals(4, field.near(0, 0, 4_000).size(), "four regions on the planet");
        for (RelicField.Spot spot : field.near(0, 0, 4_000)) {
            assertTrue(planet.holds(spot.at().getX(), spot.at().getZ()));
        }
        assertEquals(null, field.in(4, 0), "off the planet");
    }

    @Test
    void theNearestComesFirstAndNothingIsOutOfRange() {
        RelicField field = field(11L);
        List<RelicField.Spot> spots = field.near(30_000, -30_000, 5_000);
        assertTrue(spots.size() >= 5, "found " + spots.size());
        double last = 0.0;
        for (RelicField.Spot spot : spots) {
            double away = Math.hypot(spot.at().getX() - 30_000, spot.at().getZ() + 30_000);
            assertTrue(away <= 5_000 && away >= last, "at " + away + " after " + last);
            last = away;
        }
    }

    @Test
    void aHiddenWreckKeepsItsSeedAndStaysInItsRegion() {
        int[] asked = new int[6];
        RelicField open = field(7L);
        RelicField hiding = field(7L).hidingIn((at, minX, maxX, minZ, maxZ, floor, ceiling) -> {
            asked[0] = minX;
            asked[1] = maxX;
            asked[2] = minZ;
            asked[3] = maxZ;
            return new net.minecraft.core.BlockPos(minX, at.getY() + 5, maxZ);
        });
        RelicField.Spot plain = open.in(4, -3);
        RelicField.Spot hidden = hiding.in(4, -3);
        assertEquals(plain.seed(), hidden.seed(), "hiding changed the wreck's seed, so its design");
        assertEquals(plain.turns(), hidden.turns());
        assertEquals(new net.minecraft.core.BlockPos(asked[0], plain.at().getY() + 5, asked[3]), hidden.at());
        assertEquals(4, hiding.regionOf(asked[0]), "the box starts outside the region");
        assertEquals(4, hiding.regionOf(asked[1]), "the box ends outside the region");
        assertEquals(-3, hiding.regionOf(asked[2]));
        assertEquals(-3, hiding.regionOf(asked[3]));
        assertTrue(asked[0] > 4 * REGION && asked[1] < 5 * REGION - 1, "the box keeps no margin");
        RelicField.Spot stays = field(7L).hidingIn((at, minX, maxX, minZ, maxZ, floor, ceiling) -> null).in(4, -3);
        assertEquals(plain, stays, "a null hideaway moved the wreck");
    }
}
